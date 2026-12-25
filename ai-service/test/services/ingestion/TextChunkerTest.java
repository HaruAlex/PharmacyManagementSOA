package services.ingestion;

import models.DocumentChunk;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TextChunkerTest {
    @Test
    void chunksLargeSectionWithOverlapAndVietnameseNormalizedKeywords() {
        String paraA = "Quy trình xuất kho theo nguyên tắc FEFO ưu tiên lô sắp hết hạn. ".repeat(18);
        String paraB = "Thuốc kê đơn RX và CONTROLLED bắt buộc có đơn thuốc hợp lệ trước khi bán. ".repeat(18);
        String paraC = "Kiểm kê Stocktake không cho phép hoàn tất khi còn dòng chưa đếm. ".repeat(18);
        ParsedSection section = new ParsedSection("Quy trình tổng hợp", paraA + "\n\n" + paraB + "\n\n" + paraC);

        TextChunker chunker = new TextChunker(1200, 1600, 200);
        List<DocumentChunk> chunks = chunker.chunk(9, List.of(section));

        assertThat(chunks.size()).isGreaterThanOrEqualTo(2);
        assertThat(chunks.get(0).getDocumentId()).isEqualTo(9);
        assertThat(chunks.get(0).getChunkOrder()).isEqualTo(1);
        assertThat(chunks.get(0).getSectionTitle()).isEqualTo("Quy trình tổng hợp");
        assertThat(chunks.get(0).getNormalizedKeywords()).contains("fefo");
        assertThat(chunks.get(0).getNormalizedKeywords()).contains("xuat");
        assertThat(chunks.get(0).getTokenEstimate()).isGreaterThan(0);
    }
}
