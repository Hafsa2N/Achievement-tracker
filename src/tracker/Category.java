package tracker;

public enum Category {
    CERTIFICATION("Certification / Course"),
    INTERNSHIP("Internship"),
    COMPETITION("Competition / Hackathon"),
    WORKSHOP("Workshop / Seminar"),
    PUBLICATION("Publication / Paper"),
    PROJECT("Project"),
    AWARD("Award / Scholarship"),
    LEADERSHIP("Leadership / Volunteering"),
    EXTRACURRICULAR("Sports / Cultural"),
    OTHER("Other");

    private final String label;

    Category(String label) { this.label = label; }

    public String label() { return label; }

    /** Folder-safe short name used when organising files on disk. */
    public String folderName() {
        return label.replace(" / ", "-").replace(' ', '_');
    }

    @Override
    public String toString() { return label; }
}
