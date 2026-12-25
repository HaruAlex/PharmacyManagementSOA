package services.ingestion;

import utils.AiApiException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Đọc tài liệu Markdown UTF-8 và bảo toàn cây tiêu đề làm SectionTitle.
 */
public final class MarkdownDocumentParser implements DocumentParser {
    private static final Pattern HEADING_PATTERN = Pattern.compile("^(#{1,6})\\s+(.*)$");

    @Override
    public boolean supports(String fileType) {
        return "MD".equalsIgnoreCase(fileType);
    }

    @Override
    public List<ParsedSection> parse(Path filePath) {
        final String text;
        try {
            text = Files.readString(filePath, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new AiApiException(422, "EXTRACTION_FAILED", "Không thể đọc tệp Markdown UTF-8", e);
        }

        if (text.isBlank()) {
            throw new AiApiException(422, "EXTRACTION_FAILED", "Tệp Markdown không có nội dung văn bản");
        }

        List<ParsedSection> sections = new ArrayList<>();
        String currentHeading = "Tổng quan";
        StringBuilder buffer = new StringBuilder();
        String[] lines = text.replace("\r\n", "\n").split("\n");

        for (String line : lines) {
            Matcher matcher = HEADING_PATTERN.matcher(line.trim());
            if (matcher.matches()) {
                flush(sections, currentHeading, buffer);
                currentHeading = matcher.group(2).trim();
            } else {
                buffer.append(line).append('\n');
            }
        }
        flush(sections, currentHeading, buffer);

        if (sections.isEmpty()) {
            throw new AiApiException(422, "EXTRACTION_FAILED", "Tệp Markdown không có nội dung văn bản hợp lệ");
        }
        return sections;
    }

    private static void flush(List<ParsedSection> sections, String heading, StringBuilder buffer) {
        String body = buffer.toString().trim();
        if (!body.isEmpty()) {
            sections.add(new ParsedSection(heading, body));
        }
        buffer.setLength(0);
    }
}
