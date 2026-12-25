package services.ingestion;

import java.nio.file.Path;
import java.util.List;

public interface DocumentParser {
    boolean supports(String fileType);

    List<ParsedSection> parse(Path filePath);
}
