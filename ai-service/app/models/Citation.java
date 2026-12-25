package models;

public record Citation(
        int documentId,
        String documentTitle,
        String sectionTitle,
        int chunkId) {
}
