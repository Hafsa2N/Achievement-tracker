package tracker;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Guesses title, category, issuer and date for a certificate/document
 * from its text content and file name using keyword rules.
 */
public final class AutoClassifier {
    private AutoClassifier() { }

    private static final Map<Category, String[]> KEYWORDS = new LinkedHashMap<>();
    static {
        KEYWORDS.put(Category.INTERNSHIP, new String[]{"internship", "intern ", "intern,", "summer intern", "industrial training", "offer letter", "experience letter"});
        KEYWORDS.put(Category.COMPETITION, new String[]{"hackathon", "competition", "contest", "winner", "runner up", "runner-up", "first prize", "second prize", "third prize", "1st place", "2nd place", "3rd place", "finalist", "olympiad", "codeathon", "ideathon", "challenge"});
        KEYWORDS.put(Category.PUBLICATION, new String[]{"journal", "conference", "proceedings", "published", "publication", "paper titled", "paper entitled", "research paper", "doi", "issn", "isbn", "patent"});
        KEYWORDS.put(Category.WORKSHOP, new String[]{"workshop", "seminar", "webinar", "bootcamp", "boot camp", "guest lecture", "symposium", "fdp", "hands-on session", "training program"});
        KEYWORDS.put(Category.AWARD, new String[]{"award", "scholarship", "honour", "honor", "merit", "dean's list", "medal", "topper", "rank holder", "best student", "excellence"});
        KEYWORDS.put(Category.CERTIFICATION, new String[]{"certificate of completion", "successfully completed", "has completed", "course", "coursera", "udemy", "nptel", "edx", "certified", "certification", "specialization", "learning path", "credential", "assessment", "elite", "swayam"});
        KEYWORDS.put(Category.PROJECT, new String[]{"project", "mini project", "major project", "capstone", "prototype", "github"});
        KEYWORDS.put(Category.LEADERSHIP, new String[]{"volunteer", "coordinator", "organizer", "organiser", "club", "president", "secretary", "lead ", "nss", "ncc", "ambassador", "mentor", "core team", "committee"});
        KEYWORDS.put(Category.EXTRACURRICULAR, new String[]{"sports", "tournament", "athletic", "cricket", "football", "chess", "cultural", "dance", "music", "debate", "quiz", "fest"});
    }

    private static final String[] KNOWN_ISSUERS = {
            "Coursera", "NPTEL", "SWAYAM", "Udemy", "edX", "Google", "Microsoft", "Amazon Web Services", "AWS",
            "IBM", "Cisco", "Oracle", "Infosys", "TCS", "Wipro", "Accenture", "HackerRank", "LeetCode",
            "CodeChef", "Codeforces", "LinkedIn Learning", "Simplilearn", "Great Learning", "GeeksforGeeks",
            "Kaggle", "NVIDIA", "Meta", "Salesforce", "Red Hat", "Intel", "Unstop", "Devfolio",
            "Smart India Hackathon", "IEEE", "Springer", "Elsevier", "AICTE", "Internshala", "freeCodeCamp",
            "DataCamp", "Udacity", "Skillsoft", "Forage", "Postman", "MongoDB", "GitHub", "Adobe", "Samsung",
            "IIT Bombay", "IIT Madras", "IIT Delhi", "IIT Kharagpur", "IIT Kanpur", "IIT Roorkee", "IIT Hyderabad",
            "IISc", "NIT", "BITS Pilani"
    };

    private static final Pattern ISSUER_PHRASE = Pattern.compile(
            "(?:issued by|offered by|organi[sz]ed by|conducted by|presented by|authorized by|powered by|in association with)\\s*:?\\s*([A-Z][A-Za-z0-9&.,' -]{2,60})");

    private static final Pattern[] TITLE_PATTERNS = {
            Pattern.compile("(?i)(?:successfully\\s+completed|completion\\s+of|for\\s+completing|has\\s+completed|completed\\s+the)\\s+(?:the\\s+)?(?:online\\s+)?(?:course\\s+|program(?:me)?\\s+|specialization\\s+)?(?:on\\s+|titled\\s+|entitled\\s+)?[\"'“]?([^\\n\"”]{4,90})"),
            Pattern.compile("(?i)(?:participated\\s+in|participation\\s+in|for\\s+participating\\s+in|attended)\\s+(?:the\\s+)?[\"'“]?([^\\n\"”]{4,90})"),
            Pattern.compile("(?i)(?:paper\\s+(?:titled|entitled))\\s+[\"'“]?([^\\n\"”]{4,120})"),
            Pattern.compile("(?i)(?:internship\\s+(?:at|with|in))\\s+([^\\n]{3,80})"),
            Pattern.compile("(?i)(?:for\\s+(?:winning|securing))\\s+([^\\n]{4,90})"),
    };

    private static final String MONTHS =
            "(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)";
    private static final Pattern D_ISO = Pattern.compile("\\b(20\\d{2})[-/.](\\d{1,2})[-/.](\\d{1,2})\\b");
    private static final Pattern D_DMY = Pattern.compile("\\b(\\d{1,2})[-/.](\\d{1,2})[-/.](20\\d{2})\\b");
    private static final Pattern D_DAY_MONTH = Pattern.compile("(?i)\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+(?:of\\s+)?" + MONTHS + ",?\\s+(20\\d{2})\\b");
    private static final Pattern D_MONTH_DAY = Pattern.compile("(?i)\\b" + MONTHS + "\\.?\\s+(\\d{1,2})(?:st|nd|rd|th)?,?\\s+(20\\d{2})\\b");
    private static final Pattern D_MONTH_YEAR = Pattern.compile("(?i)\\b" + MONTHS + "\\.?,?\\s+(20\\d{2})\\b");

    public static Achievement classify(Path file) {
        String text = TextExtractor.extract(file);
        String fileName = AchievementStore.stripExt(file.getFileName().toString());
        String nameWords = fileName.replaceAll("[_\\-.]+", " ").replaceAll("([a-z])([A-Z][a-z])", "$1 $2");
        String haystack = (nameWords + "\n" + text).toLowerCase();

        Achievement a = new Achievement();
        a.source = "Auto-imported";
        a.filePath = file.toAbsolutePath().toString();
        a.category = guessCategory(haystack);
        a.issuer = guessIssuer(nameWords + "\n" + text);
        a.date = guessDate(text);
        if (a.date == null) a.date = guessDate(nameWords);
        if (a.date == null) a.date = fileDate(file);
        a.title = guessTitle(text, nameWords);
        a.description = text.isBlank()
                ? "Imported from " + file.getFileName() + " (no readable text; classified from file name)."
                : "Imported from " + file.getFileName() + ".";
        return a;
    }

    static Category guessCategory(String haystack) {
        Category best = Category.OTHER;
        int bestScore = 0;
        for (var e : KEYWORDS.entrySet()) {
            int score = 0;
            for (String k : e.getValue()) {
                int idx = 0;
                while ((idx = haystack.indexOf(k, idx)) >= 0) { score++; idx += k.length(); }
            }
            // Strong signals outweigh generic "course"/"certificate" wording.
            if (e.getKey() == Category.INTERNSHIP || e.getKey() == Category.COMPETITION
                    || e.getKey() == Category.PUBLICATION) score *= 2;
            if (score > bestScore) { bestScore = score; best = e.getKey(); }
        }
        if (best == Category.OTHER && haystack.contains("certificate")) best = Category.CERTIFICATION;
        return best;
    }

    static String guessIssuer(String text) {
        String lower = text.toLowerCase();
        String found = "";
        int foundAt = Integer.MAX_VALUE;
        for (String k : KNOWN_ISSUERS) {
            Matcher m = Pattern.compile("\\b" + Pattern.quote(k.toLowerCase()) + "\\b").matcher(lower);
            if (m.find() && (m.start() < foundAt || (m.start() == foundAt && k.length() > found.length()))) {
                found = k; foundAt = m.start();
            }
        }
        if (!found.isEmpty()) return found;
        Matcher m = ISSUER_PHRASE.matcher(text);
        if (m.find()) return m.group(1).trim().replaceAll("[.,]+$", "");
        return "";
    }

    static String guessTitle(String text, String nameWords) {
        for (Pattern p : TITLE_PATTERNS) {
            Matcher m = p.matcher(text);
            if (m.find()) {
                String t = m.group(1).trim()
                        .replaceAll("(?i)\\s+(?:on|dated|held|conducted|organi[sz]ed|offered|with a|with grade|from|during)\\b.*$", "")
                        .replaceAll("[.,;:]+$", "").trim();
                if (t.length() >= 4) return capitalise(t);
            }
        }
        // Fall back to the cleaned-up file name.
        String t = nameWords.replaceAll("(?i)\\b(certificate|cert|scan|img|image|final|copy|download(ed)?)\\b", " ")
                .replaceAll("\\b\\d{6,}\\b", " ").replaceAll("\\s+", " ").trim();
        return t.isEmpty() ? nameWords.trim() : capitalise(t);
    }

    static LocalDate guessDate(String text) {
        List<LocalDate> dates = new ArrayList<>();
        Matcher m;
        m = D_ISO.matcher(text);
        while (m.find()) add(dates, i(m.group(1)), i(m.group(2)), i(m.group(3)));
        m = D_DMY.matcher(text);
        while (m.find()) add(dates, i(m.group(3)), i(m.group(2)), i(m.group(1)));
        m = D_DAY_MONTH.matcher(text);
        while (m.find()) add(dates, i(m.group(3)), month(m.group(2)), i(m.group(1)));
        m = D_MONTH_DAY.matcher(text);
        while (m.find()) add(dates, i(m.group(3)), month(m.group(1)), i(m.group(2)));
        if (dates.isEmpty()) {
            m = D_MONTH_YEAR.matcher(text);
            while (m.find()) add(dates, i(m.group(2)), month(m.group(1)), 1);
        }
        // The issue date is usually the latest date on a certificate.
        return dates.stream().max(LocalDate::compareTo).orElse(null);
    }

    private static void add(List<LocalDate> list, int y, int mo, int d) {
        try {
            LocalDate ld = LocalDate.of(y, mo, d);
            if (!ld.isAfter(LocalDate.now()) && ld.getYear() >= 2000) list.add(ld);
        } catch (Exception ignored) { }
    }

    private static int i(String s) { return Integer.parseInt(s); }

    private static int month(String s) {
        String p = s.substring(0, 3).toLowerCase();
        for (java.time.Month mo : java.time.Month.values()) {
            if (mo.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).toLowerCase().equals(p)) return mo.getValue();
        }
        return 1;
    }

    private static LocalDate fileDate(Path file) {
        try {
            return LocalDate.ofInstant(Files.getLastModifiedTime(file).toInstant(), ZoneId.systemDefault());
        } catch (IOException e) {
            return null;
        }
    }

    private static String capitalise(String s) {
        if (s.isEmpty()) return s;
        // Only fix all-lowercase strings; keep existing capitalisation like "AWS Cloud Practitioner".
        if (!s.equals(s.toLowerCase())) return s;
        Set<String> small = Set.of("a", "an", "the", "of", "in", "on", "and", "for", "to", "at", "with");
        StringBuilder sb = new StringBuilder();
        for (String w : s.split(" ")) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0 && small.contains(w)) sb.append(w).append(' ');
            else sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)).append(' ');
        }
        return sb.toString().trim();
    }
}
