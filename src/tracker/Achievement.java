package tracker;

import java.time.LocalDate;
import java.util.UUID;

public class Achievement {
    public String id = UUID.randomUUID().toString();
    public String title = "";
    public Category category = Category.OTHER;
    public String issuer = "";
    public LocalDate date;          // may be null
    public String semester = "";    // e.g. "Sem 3"
    public String tags = "";        // comma separated
    public String description = "";
    public String filePath = "";    // organised copy of the document, if any
    public String source = "Manual"; // "Manual" or "Auto-imported"

    public Achievement copy() {
        Achievement a = new Achievement();
        a.id = id; a.title = title; a.category = category; a.issuer = issuer;
        a.date = date; a.semester = semester; a.tags = tags;
        a.description = description; a.filePath = filePath; a.source = source;
        return a;
    }

    public String yearLabel() {
        return date == null ? "Undated" : String.valueOf(date.getYear());
    }
}
