package services.ingestion;

public final class ParsedSection {
    private final String sectionTitle;
    private final String content;

    public ParsedSection(String sectionTitle, String content) {
        this.sectionTitle = sectionTitle == null ? "" : sectionTitle.trim();
        this.content = content == null ? "" : content.trim();
    }

    public String getSectionTitle() {
        return sectionTitle;
    }

    public String getContent() {
        return content;
    }
}
