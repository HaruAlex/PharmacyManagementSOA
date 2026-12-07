package services;

import clients.CatalogClient;
import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Document;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.Font;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.pdf.BaseFont;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;
import com.typesafe.config.Config;
import models.Invoice;
import models.InvoiceDetail;
import play.mvc.Http;

import javax.inject.Inject;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class InvoicePdfService {
    private final InvoiceDetailService invoiceDetailService;
    private final CatalogClient catalogClient;
    private final String configuredFontPath;

    @Inject
    public InvoicePdfService(
            InvoiceDetailService invoiceDetailService,
            CatalogClient catalogClient,
            Config config) {
        this.invoiceDetailService = invoiceDetailService;
        this.catalogClient = catalogClient;
        this.configuredFontPath = config.hasPath("sales.invoice.pdf.font-path")
                ? config.getString("sales.invoice.pdf.font-path") : null;
    }

    public byte[] generate(Invoice invoice, Http.RequestHeader request) {
        if (invoice == null || invoice.getInvoiceId() == null) {
            throw new IllegalArgumentException("Invoice must be loaded before generating a PDF");
        }

        List<InvoiceDetail> details = invoiceDetailService.getInvoiceDetailsByInvoiceId(
                invoice.getInvoiceId(), invoice.getBranchId());
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 36, 36, 40, 40);
            PdfWriter.getInstance(document, output);
            BaseFont baseFont = BaseFont.createFont(findUnicodeFont(), BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            Font titleFont = new Font(baseFont, 18, Font.BOLD);
            Font normalFont = new Font(baseFont, 10, Font.NORMAL);
            Font headerFont = new Font(baseFont, 10, Font.BOLD, BaseColor.WHITE);
            document.open();

            Paragraph title = new Paragraph("HÓA ĐƠN BÁN THUỐC", titleFont);
            title.setAlignment(Paragraph.ALIGN_CENTER);
            document.add(title);
            document.add(new Paragraph("Mã hóa đơn: " + invoice.getInvoiceCode(), normalFont));
            document.add(new Paragraph("Ngày lập: " + invoice.getInvoiceDate()
                    .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")), normalFont));
            document.add(new Paragraph("Chi nhánh: " + invoice.getBranchId(), normalFont));
            if (invoice.getCustomerId() != null) {
                document.add(new Paragraph("Khách hàng: " + invoice.getCustomerId(), normalFont));
            }
            document.add(new Paragraph(" ", normalFont));

            PdfPTable table = new PdfPTable(new float[] {4, 1.2f, 1.7f, 1.7f});
            table.setWidthPercentage(100);
            addHeader(table, "Thuốc", headerFont);
            addHeader(table, "Số lượng", headerFont);
            addHeader(table, "Đơn giá", headerFont);
            addHeader(table, "Thành tiền", headerFont);
            for (InvoiceDetail detail : details) {
                CatalogClient.DrugInfo drug = catalogClient.getDrug(
                        detail.getDrugId(), invoice.getBranchId(), request);
                table.addCell(new PdfPCell(new Phrase(drug.getName(), normalFont)));
                table.addCell(new PdfPCell(new Phrase(detail.getQuantity().toPlainString(), normalFont)));
                table.addCell(new PdfPCell(new Phrase(detail.getUnitPrice().toPlainString(), normalFont)));
                table.addCell(new PdfPCell(new Phrase(detail.getLineTotal().toPlainString(), normalFont)));
            }
            document.add(table);
            document.add(new Paragraph(" ", normalFont));
            document.add(new Paragraph("Tạm tính: " + invoice.getSubtotal().toPlainString(), normalFont));
            if (invoice.getPromotionCode() != null) {
                document.add(new Paragraph("Khuyến mãi: " + invoice.getPromotionCode()
                        + " (" + invoice.getPromotionPercent().toPlainString() + "%)", normalFont));
            }
            document.add(new Paragraph("Giảm giá: " + invoice.getDiscountAmount().toPlainString(), normalFont));
            Paragraph total = new Paragraph("Tổng thanh toán: " + invoice.getTotalAmount().toPlainString(), titleFont);
            total.setAlignment(Paragraph.ALIGN_RIGHT);
            document.add(total);
            if (invoice.getPaymentMethod() != null) {
                document.add(new Paragraph("Phương thức thanh toán: "
                        + invoice.getPaymentMethod().name(), normalFont));
            }
            document.close();
            return output.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate invoice PDF", e);
        }
    }

    private void addHeader(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(new BaseColor(45, 98, 71));
        cell.setPadding(6);
        table.addCell(cell);
    }

    private String findUnicodeFont() {
        if (configuredFontPath != null && !configuredFontPath.trim().isEmpty()) {
            if (Files.isRegularFile(Path.of(configuredFontPath))) {
                return configuredFontPath;
            }
            throw new IllegalStateException("Configured invoice PDF font does not exist: " + configuredFontPath);
        }

        String windows = System.getenv("WINDIR");
        Path[] candidates = {
                windows == null ? null : Path.of(windows, "Fonts", "arial.ttf"),
                Path.of("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"),
                Path.of("/usr/share/fonts/truetype/liberation2/LiberationSans-Regular.ttf"),
                Path.of("/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf")
        };
        for (Path candidate : candidates) {
            if (candidate != null && Files.isRegularFile(candidate)) {
                return candidate.toString();
            }
        }
        throw new IllegalStateException(
                "A Unicode TTF font is required; configure sales.invoice.pdf.font-path");
    }
}
