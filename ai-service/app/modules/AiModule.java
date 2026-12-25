package modules;

import clients.ChatModelClient;
import clients.EmbeddingClient;
import clients.GeminiChatClient;
import clients.GeminiEmbeddingClient;
import com.google.inject.AbstractModule;
import services.ingestion.SeedKnowledgeLoader;
import services.rag.HybridRagRetrievalStrategy;
import services.rag.RetrievalStrategy;

/**
 * Module đăng ký dependency Guice cho ai-service.
 */
public class AiModule extends AbstractModule {
    @Override
    protected void configure() {
        bind(EmbeddingClient.class).to(GeminiEmbeddingClient.class);
        bind(ChatModelClient.class).to(GeminiChatClient.class);
        bind(RetrievalStrategy.class).to(HybridRagRetrievalStrategy.class);
        bind(SeedKnowledgeLoader.class).asEagerSingleton();
    }
}
