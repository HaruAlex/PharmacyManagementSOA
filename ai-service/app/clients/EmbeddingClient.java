package clients;

import java.util.List;

public interface EmbeddingClient {
    boolean isConfigured();

    String modelName();

    float[] embed(String text);

    List<float[]> embedBatch(List<String> texts);
}
