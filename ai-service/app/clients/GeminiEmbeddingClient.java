package clients;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.typesafe.config.Config;
import play.libs.Json;
import play.libs.ws.WSClient;
import play.libs.ws.WSResponse;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeoutException;

/**
 * Client gọi Google Gemini Embedding API (truyền key qua header x-goog-api-key).
 */
@Singleton
public class GeminiEmbeddingClient implements EmbeddingClient {
    private static final int BATCH_SIZE = 10;

    private final WSClient wsClient;
    private final String baseUrl;
    private final String apiKey;
    private final String embeddingModel;
    private final long timeoutMs;

    @Inject
    public GeminiEmbeddingClient(WSClient wsClient, Config config) {
        this.wsClient = wsClient;
        this.baseUrl = config.getString("ai.gemini.api-base-url").replaceAll("/+$", "");
        this.apiKey = config.hasPath("ai.gemini.api-key") ? config.getString("ai.gemini.api-key").trim() : "";
        this.embeddingModel = config.getString("ai.gemini.embedding-model").trim();
        this.timeoutMs = config.getLong("ai.gemini.timeout-ms");
    }

    @Override
    public boolean isConfigured() {
        return !apiKey.isBlank() && !apiKey.startsWith("replace-with-");
    }

    @Override
    public String modelName() {
        return embeddingModel;
    }

    @Override
    public float[] embed(String text) {
        ensureConfigured();
        String url = baseUrl + "/models/" + embeddingModel + ":embedContent";
        ObjectNode body = Json.newObject();
        ObjectNode content = body.putObject("content");
        content.putArray("parts").addObject().put("text", text);

        WSResponse response = executePostWithRetry(url, body);
        JsonNode values = response.asJson().path("embedding").path("values");
        if (!values.isArray() || values.isEmpty()) {
            throw new GeminiProviderException(502, "AI_PROVIDER_ERROR",
                    "Gemini Embedding API trả về vector không hợp lệ");
        }
        return toFloatArray(values);
    }

    @Override
    public List<float[]> embedBatch(List<String> texts) {
        ensureConfigured();
        List<float[]> allVectors = new ArrayList<>(texts.size());
        String url = baseUrl + "/models/" + embeddingModel + ":batchEmbedContents";
        String modelPath = "models/" + embeddingModel;

        for (int start = 0; start < texts.size(); start += BATCH_SIZE) {
            int end = Math.min(texts.size(), start + BATCH_SIZE);
            ObjectNode payload = Json.newObject();
            ArrayNode requests = payload.putArray("requests");
            for (int i = start; i < end; i++) {
                ObjectNode req = requests.addObject();
                req.put("model", modelPath);
                req.putObject("content").putArray("parts").addObject().put("text", texts.get(i));
            }
            WSResponse response = executePostWithRetry(url, payload);
            JsonNode embeddings = response.asJson().path("embeddings");
            if (!embeddings.isArray() || embeddings.size() != (end - start)) {
                throw new GeminiProviderException(502, "AI_PROVIDER_ERROR",
                        "Gemini batchEmbedContents trả về số lượng vector không khớp");
            }
            for (JsonNode item : embeddings) {
                allVectors.add(toFloatArray(item.path("values")));
            }
        }
        return allVectors;
    }

    private WSResponse executePostWithRetry(String url, ObjectNode body) {
        int maxAttempts = 2;
        for (int attempt = 0; attempt < maxAttempts; attempt++) {
            try {
                WSResponse response = wsClient.url(url)
                        .addHeader("Content-Type", "application/json")
                        .addHeader("x-goog-api-key", apiKey)
                        .setRequestTimeout(timeoutMs)
                        .post(body)
                        .toCompletableFuture()
                        .join();

                int status = response.getStatus();
                if (status >= 200 && status < 300) {
                    return response;
                }
                if (status == 429 && attempt + 1 < maxAttempts) {
                    sleepQuietly(1200L);
                    continue;
                }
                if (status == 429) {
                    throw new GeminiProviderException(429, "AI_PROVIDER_RATE_LIMITED",
                            "Gemini Embedding API tạm vượt hạn ngạch gọi, vui lòng thử lại sau");
                }
                throw new GeminiProviderException(502, "AI_PROVIDER_ERROR",
                        "Gemini Embedding API lỗi HTTP " + status);
            } catch (GeminiProviderException e) {
                throw e;
            } catch (CompletionException e) {
                Throwable cause = e.getCause() == null ? e : e.getCause();
                if (cause instanceof TimeoutException || cause instanceof SocketTimeoutException) {
                    throw new GeminiProviderException(504, "AI_PROVIDER_TIMEOUT",
                            "Gemini Embedding API quá thời gian chờ", cause);
                }
                throw new GeminiProviderException(502, "AI_PROVIDER_ERROR",
                        "Không thể kết nối Gemini Embedding API", cause);
            }
        }
        throw new GeminiProviderException(502, "AI_PROVIDER_ERROR", "Không thể gọi Gemini Embedding API");
    }

    private void ensureConfigured() {
        if (!isConfigured()) {
            throw new GeminiProviderException(503, "AI_SERVICE_UNAVAILABLE",
                    "Chưa cấu hình GEMINI_API_KEY cho ai-service");
        }
    }

    private static float[] toFloatArray(JsonNode values) {
        float[] vec = new float[values.size()];
        for (int i = 0; i < values.size(); i++) {
            vec[i] = (float) values.get(i).asDouble();
        }
        return vec;
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
