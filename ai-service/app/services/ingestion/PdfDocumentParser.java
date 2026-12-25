package services.ingestion;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import utils.AiApiException;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Trích xuất văn bản từ tệp PDF có lớp text bằng Apache PDFBox.
 * PDF dạng ảnh scan không có lớp text sẽ trả 422 EXTRACTION_FAILED ở Phase 1.
 */
public final class PdfDocumentParser implements DocumentParser {
    @Override
    public boolean supports(String fileType) {
        return "PDF".equalsIgnoreCase(fileType);
    }

    @Override
    public List<ParsedSection> parse(Path filePath) {
        List<ParsedSection> sections = new ArrayList<>();
        try (PDDocument document = PDDocument.load(filePath.toFile())) {
            int totalPages = document.getNumberOfPages();
            PDFTextStripper stripper = new PDFTextStripper();
            for (int page = 1; page <= totalPages; page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String pageText = stripper.getText(document);
                if (pageText != null && !pageText.isBlank()) {
                    sections.add(new ParsedSection("Trang " + page, pageText.trim()));
                }
            }
        } catch (IOException e) {
            throw new AiApiException(422, "EXTRACTION_FAILED", "Không thể đọc nội dung tệp PDF: " + e.getMessage(), e);
        }

        if (sections.isEmpty()) {
            throw new AiApiException(
                    422,
                    "EXTRACTION_FAILED",
                    "Tệp PDF không có lớp văn bản để trích xuất (PDF dạng ảnh scan chưa được hỗ trợ ở Phase 1)");
        }
        return sections;
    }
}
