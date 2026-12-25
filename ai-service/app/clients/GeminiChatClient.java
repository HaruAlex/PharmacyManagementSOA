package clients;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.typesafe.config.Config;
import play.libs.Json;
import play.libs.ws.WSClient;
import play.libs.ws.WSResponse;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.net.SocketTimeoutException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeoutException;

/**
 * Client gọi Google Gemini Chat API (generateContent) xuất JSON có cấu trúc.
 * Truyền API key qua header x-goog-api-key, bảo vệ bằng GeminiCircuitBreaker.
 */
@Singleton
public class GeminiChatClient implements ChatModelClient {
    private final WSClient wsClient;
    private final GeminiCircuitBreaker circuitBreaker;
    private final String baseUrl;
    private final String apiKey;
    private final String chatModel;
    private final long timeoutMs;

    @Inject
    public GeminiChatClient(WSClient wsClient, GeminiCircuitBreaker circuitBreaker, Config config) {
        this.wsClient = wsClient;
        this.circuitBreaker = circuitBreaker;
        this.baseUrl = config.getString("ai.gemini.api-base-url").replaceAll("/+$", "");
        this.apiKey = config.hasPath("ai.gemini.api-key") ? config.getString("ai.gemini.api-key").trim() : "";
        this.chatModel = config.getString("ai.gemini.chat-model").trim();
        this.timeoutMs = config.getLong("ai.gemini.timeout-ms");
    }

    @Override
    public ChatCompletionResult generate(String systemInstruction, String userPrompt) {
        if (apiKey.isBlank() || apiKey.startsWith("replace-with-")) {
            throw new GeminiProviderException(503, "AI_SERVICE_UNAVAILABLE",
                    "Trợ lý AI chưa được cấu hình GEMINI_API_KEY");
        }
        if (!circuitBreaker.allowRequest()) {
            throw new GeminiProviderException(503, "AI_SERVICE_UNAVAILABLE",
                    "Trợ lý AI tạm thời gián đoạn để bảo vệ hệ thống, vui lòng thử lại sau 30 giây");
        }

        String url = baseUrl + "/models/" + chatModel + ":generateContent";
        ObjectNode body = Json.newObject();
        body.putObject("system_instruction").putArray("parts").addObject().put("text", systemInstruction);
        body.putArray("contents").addObject()
                .put("role", "user")
                .putArray("parts").addObject().put("text", userPrompt);
        ObjectNode genConfig = body.putObject("generationConfig");
        genConfig.put("temperature", 0.2);
        genConfig.put("responseMimeType", "application/json");

        try {
            WSResponse response = wsClient.url(url)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("x-goog-api-key", apiKey)
                    .setRequestTimeout(timeoutMs)
                    .post(body)
                    .toCompletableFuture()
                    .join();

            int status = response.getStatus();
            if (status == 429) {
                circuitBreaker.recordFailure();
                throw new GeminiProviderException(429, "AI_PROVIDER_RATE_LIMITED",
                        "Hệ thống AI đang quá tải hạn ngạch, vui lòng thử lại sau ít phút");
            }
            if (status < 200 || status >= 300) {
                circuitBreaker.recordFailure();
                throw new GeminiProviderException(502, "AI_PROVIDER_ERROR",
                        "Gemini API trả mã lỗi HTTP " + status);
            }

            JsonNode json = response.asJson();
            JsonNode textNode = json.path("candidates").path(0).path("content").path("parts").path(0).path("text");
            if (textNode.isMissingNode() || textNode.asText().isBlank()) {
                circuitBreaker.recordFailure();
                throw new GeminiProviderException(502, "AI_PROVIDER_ERROR",
                        "Gemini API trả phản hồi rỗng");
            }

            JsonNode usage = json.path("usageMetadata");
            int promptTokens = usage.path("promptTokenCount").asInt(0);
            int completionTokens = usage.path("candidatesTokenCount").asInt(0);
            circuitBreaker.recordSuccess();
            return new ChatCompletionResult(textNode.asText(), promptTokens, completionTokens);
        } catch (GeminiProviderException e) {
            throw e;
        } catch (CompletionException e) {
            circuitBreaker.recordFailure();
            Throwable cause = e.getCause() == null ? e : e.getCause();
            if (cause instanceof TimeoutException || cause instanceof SocketTimeoutException) {
                throw new GeminiProviderException(504, "AI_PROVIDER_TIMEOUT",
                        "Trợ lý AI phản hồi quá thời gian chờ, vui lòng thử lại", cause);
            }
            throw new GeminiProviderException(502, "AI_PROVIDER_ERROR",
                    "Không thể kết nối tới Gemini API", cause);
        } catch (RuntimeException e) {
            circuitBreaker.recordFailure();
            throw new GeminiProviderException(502, "AI_PROVIDER_ERROR",
                    "Lỗi xử lý phản hồi từ Gemini API", e);
        }
    }
}
