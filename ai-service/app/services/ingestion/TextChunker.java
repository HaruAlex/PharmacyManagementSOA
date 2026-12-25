package services.ingestion;

import models.DocumentChunk;

import java.util.ArrayList;
import java.util.List;

/**
 * Chia văn bản theo ranh giới section/paragraph kèm vùng chồng lấp (overlap)
 * để giữ mạch ngữ nghĩa tiếng Việt (~1.800–2.800 ký tự, overlap ~350 ký tự).
 */
public final class TextChunker {
    public static final int DEFAULT_TARGET_CHARS = 2000;
    public static final int DEFAULT_MAX_CHARS = 2800;
    public static final int DEFAULT_OVERLAP_CHARS = 350;

    private final int targetChars;
    private final int maxChars;
    private final int overlapChars;

    public TextChunker() {
        this(DEFAULT_TARGET_CHARS, DEFAULT_MAX_CHARS, DEFAULT_OVERLAP_CHARS);
    }

    public TextChunker(int targetChars, int maxChars, int overlapChars) {
        this.targetChars = targetChars;
        this.maxChars = maxChars;
        this.overlapChars = Math.min(overlapChars, targetChars / 2);
    }

    public List<DocumentChunk> chunk(int documentId, List<ParsedSection> sections) {
        List<DocumentChunk> result = new ArrayList<>();
        int order = 0;

        for (ParsedSection section : sections) {
            String sectionTitle = section.getSectionTitle().isBlank() ? "Nội dung" : section.getSectionTitle();
            String content = section.getContent().replace("\r\n", "\n").trim();
            if (content.isEmpty()) {
                continue;
            }

            if (content.length() <= maxChars) {
                result.add(buildChunk(documentId, ++order, sectionTitle, content));
                continue;
            }

            String[] paragraphs = content.split("\n\\s*\n");
            StringBuilder current = new StringBuilder();
            for (String rawParagraph : paragraphs) {
                String paragraph = rawParagraph.trim();
                if (paragraph.isEmpty()) {
                    continue;
                }
                if (paragraph.length() > maxChars) {
                    if (current.length() > 0) {
                        result.add(buildChunk(documentId, ++order, sectionTitle, current.toString().trim()));
                        current.setLength(0);
                    }
                    int start = 0;
                    while (start < paragraph.length()) {
                        int end = Math.min(paragraph.length(), start + targetChars);
                        if (end < paragraph.length()) {
                            int space = paragraph.lastIndexOf(' ', end);
                            if (space > start + targetChars / 2) {
                                end = space;
                            }
                        }
                        String piece = paragraph.substring(start, end).trim();
                        if (!piece.isEmpty()) {
                            result.add(buildChunk(documentId, ++order, sectionTitle, piece));
                        }
                        if (end >= paragraph.length()) {
                            break;
                        }
                        start = Math.max(end - overlapChars, start + 1);
                    }
                    continue;
                }

                if (current.length() > 0 && current.length() + paragraph.length() + 2 > targetChars) {
                    String flushed = current.toString().trim();
                    result.add(buildChunk(documentId, ++order, sectionTitle, flushed));
                    String overlap = tailOverlap(flushed, overlapChars);
                    current.setLength(0);
                    if (!overlap.isEmpty()) {
                        current.append(overlap).append("\n\n");
                    }
                }
                if (current.length() > 0) {
                    current.append("\n\n");
                }
                current.append(paragraph);
            }

            if (current.length() > 0) {
                result.add(buildChunk(documentId, ++order, sectionTitle, current.toString().trim()));
            }
        }
        return result;
    }

    private DocumentChunk buildChunk(int documentId, int order, String sectionTitle, String content) {
        DocumentChunk chunk = new DocumentChunk();
        chunk.setDocumentId(documentId);
        chunk.setChunkOrder(order);
        chunk.setSectionTitle(sectionTitle.length() > 300 ? sectionTitle.substring(0, 300) : sectionTitle);
        chunk.setContent(content);
        chunk.setNormalizedKeywords(VietnameseTextNormalizer.buildKeywords(sectionTitle, content));
        chunk.setTokenEstimate(Math.max(1, (int) Math.ceil(content.length() / 3.5)));
        return chunk;
    }

    private String tailOverlap(String text, int length) {
        if (length <= 0 || text.length() <= length) {
            return text;
        }
        int start = text.length() - length;
        int space = text.indexOf(' ', start);
        if (space >= 0 && space + 1 < text.length()) {
            return text.substring(space + 1).trim();
        }
        return text.substring(start).trim();
    }
}
