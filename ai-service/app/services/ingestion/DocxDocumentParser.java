package services.ingestion;

import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import utils.AiApiException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Trích xuất tiêu đề, đoạn văn và bảng biểu từ tệp DOCX bằng Apache POI.
 */
public final class DocxDocumentParser implements DocumentParser {
    @Override
    public boolean supports(String fileType) {
        return "DOCX".equalsIgnoreCase(fileType);
    }

    @Override
    public List<ParsedSection> parse(Path filePath) {
        List<ParsedSection> sections = new ArrayList<>();
        String currentHeading = "Tổng quan";
        StringBuilder buffer = new StringBuilder();

        try (InputStream in = Files.newInputStream(filePath);
             XWPFDocument doc = new XWPFDocument(in)) {
            for (IBodyElement element : doc.getBodyElements()) {
                if (element instanceof XWPFParagraph paragraph) {
                    String text = paragraph.getText() == null ? "" : paragraph.getText().trim();
                    if (text.isEmpty()) {
                        continue;
                    }
                    String style = paragraph.getStyle() == null ? "" : paragraph.getStyle().toLowerCase(Locale.ROOT);
                    if (style.contains("heading") || style.contains("title")) {
                        flush(sections, currentHeading, buffer);
                        currentHeading = text;
                    } else {
                        buffer.append(text).append('\n');
                    }
                } else if (element instanceof XWPFTable table) {
                    String tableText = extractTable(table);
                    if (!tableText.isEmpty()) {
                        buffer.append(tableText).append('\n');
                    }
                }
            }
            flush(sections, currentHeading, buffer);
        } catch (IOException | RuntimeException e) {
            throw new AiApiException(422, "EXTRACTION_FAILED", "Không thể đọc nội dung tệp DOCX: " + e.getMessage(), e);
        }

        if (sections.isEmpty()) {
            throw new AiApiException(422, "EXTRACTION_FAILED", "Tệp DOCX không có nội dung văn bản để trích xuất");
        }
        return sections;
    }

    private static String extractTable(XWPFTable table) {
        StringBuilder sb = new StringBuilder();
        for (XWPFTableRow row : table.getRows()) {
            List<String> cells = new ArrayList<>();
            for (XWPFTableCell cell : row.getTableCells()) {
                String value = cell.getText() == null ? "" : cell.getText().trim().replaceAll("\\s+", " ");
                cells.add(value);
            }
            if (cells.stream().anyMatch(v -> !v.isEmpty())) {
                sb.append(String.join(" | ", cells)).append('\n');
            }
        }
        return sb.toString().trim();
    }

    private static void flush(List<ParsedSection> sections, String heading, StringBuilder buffer) {
        String body = buffer.toString().trim();
        if (!body.isEmpty()) {
            sections.add(new ParsedSection(heading, body));
        }
        buffer.setLength(0);
    }
}
