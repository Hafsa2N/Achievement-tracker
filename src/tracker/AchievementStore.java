package tracker;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;

/**
 * Saves achievements to a tab-separated file and keeps attached documents
 * organised on disk as  files/&lt;Year&gt;/&lt;Category&gt;/&lt;Title&gt;.ext
 */
public class AchievementStore {
    private static final String HEADER =
            "id\ttitle\tcategory\tissuer\tdate\tsemester\ttags\tdescription\tfilePath\tsource";

    private final Path dataDir;
    private final Path dbFile;
    private final Path filesDir;
    private final Path inboxDir;
    private final List<Achievement> items = new ArrayList<>();

    public AchievementStore(Path dataDir) throws IOException {
        this.dataDir = dataDir;
        this.dbFile = dataDir.resolve("achievements.tsv");
        this.filesDir = dataDir.resolve("files");
        this.inboxDir = dataDir.resolve("Inbox");
        Files.createDirectories(filesDir);
        Files.createDirectories(inboxDir);
        load();
    }

    public Path dataDir() { return dataDir; }
    public Path inboxDir() { return inboxDir; }
    public List<Achievement> all() { return Collections.unmodifiableList(items); }

    // ---------- CRUD ----------

    public void add(Achievement a) throws IOException {
        organise(a);
        items.add(a);
        save();
    }

    public void update(Achievement a) throws IOException {
        organise(a);
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).id.equals(a.id)) { items.set(i, a); break; }
        }
        save();
    }

    public void delete(Achievement a, boolean deleteFile) throws IOException {
        items.removeIf(x -> x.id.equals(a.id));
        if (deleteFile && !a.filePath.isBlank()) {
            Path p = Paths.get(a.filePath);
            if (p.startsWith(filesDir)) Files.deleteIfExists(p);
        }
        save();
    }

    /** True if a document with identical content is already stored. */
    public boolean isDuplicate(Path file) {
        try {
            long size = Files.size(file);
            for (Achievement a : items) {
                if (a.filePath.isBlank()) continue;
                Path p = Paths.get(a.filePath);
                if (Files.exists(p) && Files.size(p) == size && Files.mismatch(p, file) == -1) return true;
            }
        } catch (IOException ignored) { }
        return false;
    }

    // ---------- file organisation ----------

    /**
     * Copies (or moves, if already managed) the attached document into
     * files/&lt;Year&gt;/&lt;Category&gt;/ and updates a.filePath.
     */
    private void organise(Achievement a) throws IOException {
        if (a.filePath == null || a.filePath.isBlank()) return;
        Path src = Paths.get(a.filePath);
        if (!Files.exists(src)) return;

        Path targetDir = filesDir.resolve(a.yearLabel()).resolve(a.category.folderName());
        String ext = extension(src.getFileName().toString());
        String base = safeName(a.title.isBlank() ? stripExt(src.getFileName().toString()) : a.title);

        // Already in the right folder with the right name? Nothing to do.
        if (src.getParent() != null && src.getParent().equals(targetDir)
                && stripExt(src.getFileName().toString()).startsWith(base)) return;

        Files.createDirectories(targetDir);
        Path target = targetDir.resolve(base + ext);
        int n = 2;
        while (Files.exists(target)) target = targetDir.resolve(base + " (" + n++ + ")" + ext);

        boolean managed = src.startsWith(filesDir) || src.startsWith(inboxDir);
        if (managed) Files.move(src, target);
        else Files.copy(src, target);
        a.filePath = target.toString();
        if (managed) cleanEmptyDirs(src.getParent());
    }

    private void cleanEmptyDirs(Path dir) {
        try {
            while (dir != null && dir.startsWith(filesDir) && !dir.equals(filesDir)) {
                try (var s = Files.list(dir)) { if (s.findAny().isPresent()) return; }
                Files.delete(dir);
                dir = dir.getParent();
            }
        } catch (IOException ignored) { }
    }

    static String safeName(String s) {
        String r = s.replaceAll("[\\\\/:*?\"<>|\\r\\n\\t]", " ").replaceAll("\\s+", " ").trim();
        if (r.length() > 80) r = r.substring(0, 80).trim();
        return r.isEmpty() ? "document" : r;
    }

    static String extension(String name) {
        int i = name.lastIndexOf('.');
        return i > 0 ? name.substring(i).toLowerCase() : "";
    }

    static String stripExt(String name) {
        int i = name.lastIndexOf('.');
        return i > 0 ? name.substring(0, i) : name;
    }

    // ---------- persistence ----------

    private void load() throws IOException {
        items.clear();
        if (!Files.exists(dbFile)) return;
        List<String> lines = Files.readAllLines(dbFile, StandardCharsets.UTF_8);
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) continue;
            String[] f = line.split("\t", -1);
            if (f.length < 10) continue;
            Achievement a = new Achievement();
            a.id = unesc(f[0]);
            a.title = unesc(f[1]);
            try { a.category = Category.valueOf(unesc(f[2])); } catch (Exception e) { a.category = Category.OTHER; }
            a.issuer = unesc(f[3]);
            String d = unesc(f[4]);
            a.date = d.isBlank() ? null : LocalDate.parse(d);
            a.semester = unesc(f[5]);
            a.tags = unesc(f[6]);
            a.description = unesc(f[7]);
            a.filePath = unesc(f[8]);
            a.source = unesc(f[9]);
            items.add(a);
        }
    }

    private void save() throws IOException {
        StringBuilder sb = new StringBuilder(HEADER).append('\n');
        for (Achievement a : items) {
            sb.append(String.join("\t",
                    esc(a.id), esc(a.title), esc(a.category.name()), esc(a.issuer),
                    esc(a.date == null ? "" : a.date.toString()), esc(a.semester), esc(a.tags),
                    esc(a.description), esc(a.filePath), esc(a.source))).append('\n');
        }
        Path tmp = dbFile.resolveSibling("achievements.tsv.tmp");
        Files.writeString(tmp, sb.toString(), StandardCharsets.UTF_8);
        Files.move(tmp, dbFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\t", "\\t").replace("\r", "").replace("\n", "\\n");
    }

    private static String unesc(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                sb.append(n == 't' ? '\t' : n == 'n' ? '\n' : n);
            } else sb.append(c);
        }
        return sb.toString();
    }

    // ---------- export ----------

    public void exportCsv(Path out, List<Achievement> list) throws IOException {
        StringBuilder sb = new StringBuilder("Title,Category,Issuer,Date,Semester,Tags,Description,File\n");
        for (Achievement a : list) {
            sb.append(String.join(",", csv(a.title), csv(a.category.label()), csv(a.issuer),
                    csv(a.date == null ? "" : a.date.toString()), csv(a.semester), csv(a.tags),
                    csv(a.description), csv(a.filePath))).append('\n');
        }
        Files.writeString(out, sb.toString(), StandardCharsets.UTF_8);
    }

    private static String csv(String s) {
        if (s == null) s = "";
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
