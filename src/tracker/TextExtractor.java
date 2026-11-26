package tracker;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.Inflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Best-effort, dependency-free text extraction from documents.
 * Supports .txt/.md, .docx and simple text-based PDFs.
 * Images and scanned PDFs return "" (classification then relies on the file name).
 */
public final class TextExtractor {
    private TextExtractor() { }

    public static String extract(Path file) {
        String name = file.getFileName().toString().toLowerCase();
        try {
            if (name.endsWith(".txt") || name.endsWith(".md")) return Files.readString(file, StandardCharsets.UTF_8);
            if (name.endsWith(".docx")) return docx(file);
            if (name.endsWith(".pdf")) return pdf(Files.readAllBytes(file));
        } catch (Exception ignored) { }
        return "";
    }

    // ---------- DOCX ----------

    private static String docx(Path file) throws IOException {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            ZipEntry e = zip.getEntry("word/document.xml");
            if (e == null) return "";
            try (InputStream in = zip.getInputStream(e)) {
                String xml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                xml = xml.replaceAll("</w:p>", "\n").replaceAll("<w:tab/>", " ");
                String text = xml.replaceAll("<[^>]+>", "");
                return text.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                        .replace("&quot;", "\"").replace("&apos;", "'");
            }
        }
    }

    // ---------- PDF ----------

    private static final Pattern STREAM = Pattern.compile("stream\\r?\\n");
    private static final Pattern INFO_STRING =
            Pattern.compile("/(Title|Subject|Keywords)\\s*\\(((?:\\\\.|[^\\\\)])*)\\)");

    private static String pdf(byte[] bytes) {
        String raw = new String(bytes, StandardCharsets.ISO_8859_1);
        StringBuilder out = new StringBuilder();

        // Document info (title/subject/keywords) often names the course.
        Matcher info = INFO_STRING.matcher(raw);
        while (info.find()) out.append(unescapePdf(info.group(2))).append('\n');

        Matcher m = STREAM.matcher(raw);
        int pos = 0;
        while (m.find(pos)) {
            int start = m.end();
            int end = raw.indexOf("endstream", start);
            if (end < 0) break;
            int dictStart = Math.max(0, raw.lastIndexOf("obj", m.start()));
            String dict = raw.substring(dictStart, m.start());
            byte[] data = java.util.Arrays.copyOfRange(bytes, start, end);
            String content = null;
            if (dict.contains("/FlateDecode")) {
                byte[] inflated = inflate(data);
                if (inflated != null) content = new String(inflated, StandardCharsets.ISO_8859_1);
            } else if (!dict.contains("/Filter")) {
                content = new String(data, StandardCharsets.ISO_8859_1);
            }
            if (content != null && (content.contains("Tj") || content.contains("TJ"))) {
                out.append(textFromContentStream(content)).append('\n');
            }
            pos = end + 9;
        }
        return out.toString();
    }

    private static byte[] inflate(byte[] data) {
        Inflater inf = new Inflater();
        try {
            inf.setInput(data);
            ByteArrayOutputStream bos = new ByteArrayOutputStream(data.length * 4);
            byte[] buf = new byte[8192];
            while (!inf.finished()) {
                int n = inf.inflate(buf);
                if (n == 0) {
                    if (inf.needsInput() || inf.needsDictionary()) break;
                }
                bos.write(buf, 0, n);
                if (bos.size() > 20_000_000) break;
            }
            return bos.toByteArray();
        } catch (Exception e) {
            return null;
        } finally {
            inf.end();
        }
    }

    /** Pulls literal strings out of text-showing operators; starts a new line on each BT/Td/T*. */
    private static String textFromContentStream(String c) {
        StringBuilder sb = new StringBuilder();
        int i = 0, n = c.length();
        while (i < n) {
            char ch = c.charAt(i);
            if (ch == '(') {
                int depth = 1;
                StringBuilder s = new StringBuilder();
                i++;
                while (i < n && depth > 0) {
                    char x = c.charAt(i);
                    if (x == '\\' && i + 1 < n) { s.append(x).append(c.charAt(i + 1)); i += 2; continue; }
                    if (x == '(') depth++;
                    else if (x == ')' && --depth == 0) break;
                    s.append(x);
                    i++;
                }
                sb.append(unescapePdf(s.toString()));
                i++;
            } else if (ch == 'E' && c.startsWith("ET", i)) {
                sb.append('\n');
                i += 2;
            } else if (ch == 'T' && i + 1 < n && (c.charAt(i + 1) == 'd' || c.charAt(i + 1) == 'D' || c.charAt(i + 1) == '*')) {
                sb.append(' ');
                i += 2;
            } else {
                i++;
            }
        }
        // Keep only printable characters so garbled custom-encoded fonts don't pollute matching.
        return sb.toString().replaceAll("[^\\x20-\\x7E\\n]", " ");
    }

    private static String unescapePdf(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 >= s.length()) { sb.append(c); continue; }
            char n = s.charAt(++i);
            switch (n) {
                case 'n' -> sb.append('\n');
                case 'r', 't', 'b', 'f' -> sb.append(' ');
                case '(', ')', '\\' -> sb.append(n);
                default -> {
                    if (n >= '0' && n <= '7') {
                        int j = i, v = 0;
                        while (j < s.length() && j < i + 3 && s.charAt(j) >= '0' && s.charAt(j) <= '7') {
                            v = v * 8 + (s.charAt(j) - '0'); j++;
                        }
                        sb.append((char) v);
                        i = j - 1;
                    }
                }
            }
        }
        return sb.toString();
    }
}
