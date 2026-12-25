package services.ingestion;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import utils.AiApiException;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentParserTest {
    @TempDir
    Path tempDir;

    @Test
    void markdownParserPreservesHeadings() throws Exception {
        Path file = tempDir.resolve("sop.md");
        Files.writeString(file, "# Tieu de chinh\nMo ta dau.\n\n## Quy tac FEFO\nXuat lo gan het han truoc.", StandardCharsets.UTF_8);

        List<ParsedSection> sections = new MarkdownDocumentParser().parse(file);

        assertThat(sections).hasSize(2);
        assertThat(sections.get(0).getSectionTitle()).isEqualTo("Tieu de chinh");
        assertThat(sections.get(1).getSectionTitle()).isEqualTo("Quy tac FEFO");
        assertThat(sections.get(1).getContent()).contains("Xuat lo gan het han");
    }

    @Test
    void pdfParserExtractsTextLayerAndRejectsBlankPdf() throws Exception {
        Path textPdf = tempDir.resolve("text.pdf");
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA, 12);
                cs.newLineAtOffset(50, 700);
                cs.showText("Pharmacy FEFO SOP guideline");
                cs.endText();
            }
            doc.save(textPdf.toFile());
        }

        List<ParsedSection> sections = new PdfDocumentParser().parse(textPdf);
        assertThat(sections).hasSize(1);
        assertThat(sections.get(0).getSectionTitle()).isEqualTo("Trang 1");
        assertThat(sections.get(0).getContent()).contains("Pharmacy FEFO SOP guideline");

        Path blankPdf = tempDir.resolve("blank-scan.pdf");
        try (PDDocument doc = new PDDocument()) {
            doc.addPage(new PDPage());
            doc.save(blankPdf.toFile());
        }

        assertThatThrownBy(() -> new PdfDocumentParser().parse(blankPdf))
                .isInstanceOf(AiApiException.class)
                .satisfies(ex -> assertThat(((AiApiException) ex).status()).isEqualTo(422))
                .satisfies(ex -> assertThat(((AiApiException) ex).code()).isEqualTo("EXTRACTION_FAILED"));
    }

    @Test
    void docxParserExtractsParagraphsHeadingsAndTables() throws Exception {
        Path docx = tempDir.resolve("sop.docx");
        try (XWPFDocument doc = new XWPFDocument();
             OutputStream out = Files.newOutputStream(docx)) {
            XWPFParagraph h = doc.createParagraph();
            h.setStyle("Heading1");
            h.createRun().setText("Ban thuoc RX");

            XWPFParagraph p = doc.createParagraph();
            p.createRun().setText("Bat buoc gan don thuoc hop le.");

            XWPFTable table = doc.createTable(2, 2);
            table.getRow(0).getCell(0).setText("Loai");
            table.getRow(0).getCell(1).setText("Yeu cau");
            table.getRow(1).getCell(0).setText("RX");
            table.getRow(1).getCell(1).setText("Co don");
            doc.write(out);
        }

        List<ParsedSection> sections = new DocxDocumentParser().parse(docx);
        assertThat(sections).isNotEmpty();
        assertThat(sections.get(0).getSectionTitle()).isEqualTo("Ban thuoc RX");
        assertThat(sections.get(0).getContent()).contains("Bat buoc gan don thuoc hop le.");
        assertThat(sections.get(0).getContent()).contains("RX | Co don");
    }
}
