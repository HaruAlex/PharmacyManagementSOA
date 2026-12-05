package services;

import com.itextpdf.text.Document;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.pdf.BaseFont;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import javax.inject.Singleton;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

@Singleton
public class ReportExportService {
    public byte[] toExcel(String title, List<Map<String, Object>> rows) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Report");
            List<String> columns = columns(rows);
            Row header = sheet.createRow(0);
            CellStyle headerStyle = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setBold(true);
            headerStyle.setFont(font);
            for (int i = 0; i < columns.size(); i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(columns.get(i));
                cell.setCellStyle(headerStyle);
            }
            for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
                Row row = sheet.createRow(rowIndex + 1);
                Map<String, Object> values = rows.get(rowIndex);
                for (int columnIndex = 0; columnIndex < columns.size(); columnIndex++) {
                    Cell cell = row.createCell(columnIndex);
                    writeExcelCell(cell, values.get(columns.get(columnIndex)));
                }
            }
            for (int i = 0; i < columns.size(); i++) {
                sheet.autoSizeColumn(i);
            }
            workbook.getProperties().getCoreProperties().setTitle(title);
            workbook.write(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Không thể tạo tệp Excel", exception);
        }
    }

    public byte[] toPdf(String title, List<Map<String, Object>> rows) {
        Document document = new Document(PageSize.A4.rotate());
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PdfWriter.getInstance(document, output);
            document.open();
            com.itextpdf.text.Font titleFont = pdfFont(14, com.itextpdf.text.Font.BOLD);
            com.itextpdf.text.Font headerFont = pdfFont(9, com.itextpdf.text.Font.BOLD);
            com.itextpdf.text.Font valueFont = pdfFont(9, com.itextpdf.text.Font.NORMAL);
            document.add(new Paragraph(title, titleFont));
            document.add(new Paragraph(" "));
            List<String> columns = columns(rows);
            PdfPTable table = new PdfPTable(Math.max(columns.size(), 1));
            table.setWidthPercentage(100);
            for (String column : columns) {
                table.addCell(new PdfPCell(new Phrase(column, headerFont)));
            }
            for (Map<String, Object> row : rows) {
                for (String column : columns) {
                    Object value = row.get(column);
                    table.addCell(new PdfPCell(new Phrase(value == null ? "" : value.toString(), valueFont)));
                }
            }
            document.add(table);
            document.close();
            return output.toByteArray();
        } catch (Exception exception) {
            if (document.isOpen()) {
                document.close();
            }
            throw new IllegalStateException("Không thể tạo tệp PDF", exception);
        }
    }

    private List<String> columns(List<Map<String, Object>> rows) {
        if (rows.isEmpty()) {
            return List.of("Không có dữ liệu trong khoảng thời gian đã chọn");
        }
        return new ArrayList<>(new LinkedHashSet<>(rows.get(0).keySet()));
    }

    private com.itextpdf.text.Font pdfFont(int size, int style) throws Exception {
        List<String> candidates = new ArrayList<>();
        String configuredPath = System.getenv("REPORT_PDF_FONT_PATH");
        if (configuredPath != null && !configuredPath.isBlank()) {
            candidates.add(configuredPath);
        }
        candidates.add("C:\\Windows\\Fonts\\arial.ttf");
        candidates.add("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf");
        for (String candidate : candidates) {
            if (java.nio.file.Files.isRegularFile(java.nio.file.Path.of(candidate))) {
                BaseFont baseFont = BaseFont.createFont(candidate, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
                return new com.itextpdf.text.Font(baseFont, size, style);
            }
        }
        throw new IllegalStateException("Không tìm thấy font Unicode; hãy cấu hình REPORT_PDF_FONT_PATH");
    }

    private void writeExcelCell(Cell cell, Object value) {
        if (value == null) {
            return;
        }
        if (value instanceof Number) {
            cell.setCellValue(((Number) value).doubleValue());
        } else if (value instanceof BigDecimal) {
            cell.setCellValue(((BigDecimal) value).doubleValue());
        } else {
            cell.setCellValue(value.toString());
        }
    }
}