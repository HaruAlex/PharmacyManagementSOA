package services;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ReportExportServiceTest {
    private final ReportExportService exportService = new ReportExportService();

    @Test
    public void createsExcelWorkbookWithReportHeadersAndValues() throws Exception {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("drugName", "Nhà thuốc thử nghiệm");
        row.put("revenue", new BigDecimal("12500.00"));

        byte[] content = exportService.toExcel("Báo cáo doanh thu", List.of(row));
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(content))) {
            assertEquals("drugName", workbook.getSheetAt(0).getRow(0).getCell(0).getStringCellValue());
            assertEquals("Nhà thuốc thử nghiệm", workbook.getSheetAt(0).getRow(1).getCell(0).getStringCellValue());
            assertEquals(12500.0, workbook.getSheetAt(0).getRow(1).getCell(1).getNumericCellValue(), 0.001);
        }
        assertTrue(content.length > 0);
    }

    @Test
    public void createsUnicodePdfWithReadableVietnameseText() throws Exception {
        Map<String, Object> row = Map.of("drugName", "Nhà thuốc thử nghiệm");

        byte[] content = exportService.toPdf("Báo cáo doanh thu", List.of(row));
        com.itextpdf.text.pdf.PdfReader reader = new com.itextpdf.text.pdf.PdfReader(content);
        try {
            assertEquals("%PDF", new String(content, 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
            String text = com.itextpdf.text.pdf.parser.PdfTextExtractor.getTextFromPage(reader, 1);
            assertTrue(text.contains("Báo cáo doanh thu"));
            assertTrue(text.contains("Nhà thuốc thử nghiệm"));
        } finally {
            reader.close();
        }
    }
}