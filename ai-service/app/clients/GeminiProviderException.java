package clients;

import utils.AiApiException;

/**
 * Ngoại lệ khi gọi nhà cung cấp AI (Gemini API).
 */
public class GeminiProviderException extends AiApiException {
    public GeminiProviderException(int status, String code, String message) {
        super(status, code, message);
    }

    public GeminiProviderException(int status, String code, String message, Throwable cause) {
        super(status, code, message, cause);
    }
}
