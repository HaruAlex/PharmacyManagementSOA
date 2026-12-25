package clients;

public interface ChatModelClient {
    ChatCompletionResult generate(String systemInstruction, String userPrompt);

    record ChatCompletionResult(String text, int promptTokens, int completionTokens) {
    }
}
