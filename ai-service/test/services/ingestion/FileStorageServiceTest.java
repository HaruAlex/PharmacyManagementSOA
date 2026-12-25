package services.ingestion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import utils.AiApiException;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileStorageServiceTest {
    @TempDir
    Path tempDir;

    @Test
    void storesValidMarkdownUnderUuidAndRejectsOversizeOrSpoofedFiles() {
        FileStorageService storage = new FileStorageService(tempDir, 1); // 1 MB limit for test

        FileStorageService.StoredFile stored = storage.validateAndStore(
                "../../evil/sop.md", "# SOP\nNoi dung".getBytes(StandardCharsets.UTF_8));
        assertThat(stored.originalFileName()).isEqualTo("sop.md");
        assertThat(stored.fileType()).isEqualTo("MD");
        assertThat(Path.of(stored.storedFilePath()).normalize()).startsWith(tempDir.toAbsolutePath().normalize());

        byte[] oversize = new byte[1024 * 1024 + 10];
        assertThatThrownBy(() -> storage.validateAndStore("big.md", oversize))
                .isInstanceOf(AiApiException.class)
                .satisfies(ex -> assertThat(((AiApiException) ex).status()).isEqualTo(413));

        byte[] fakePdf = "MZ\u0090\u0000not-a-pdf".getBytes(StandardCharsets.ISO_8859_1);
        assertThatThrownBy(() -> storage.validateAndStore("virus.pdf", fakePdf))
                .isInstanceOf(AiApiException.class)
                .satisfies(ex -> assertThat(((AiApiException) ex).status()).isEqualTo(415));

        assertThatThrownBy(() -> storage.validateAndStore("archive.zip", "PK\u0003\u0004abc".getBytes()))
                .isInstanceOf(AiApiException.class)
                .satisfies(ex -> assertThat(((AiApiException) ex).status()).isEqualTo(415));
    }
}
