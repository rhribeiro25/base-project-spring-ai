package com.rhribeiro.poc.infrastructure.config;

import com.rhribeiro.poc.application.port.in.AskRagUseCase;
import com.rhribeiro.poc.application.port.in.IngestKnowledgeUseCase;
import com.rhribeiro.poc.application.port.out.KnowledgeStorePort;
import com.rhribeiro.poc.application.port.out.RagModelPort;
import com.rhribeiro.poc.application.service.AskRagService;
import com.rhribeiro.poc.application.service.KnowledgeIngestionService;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class RagConfiguration {
    @Bean
    VectorStore ragVectorStore(EmbeddingModel embeddingModel) {
        return SimpleVectorStore.builder(embeddingModel).build();
    }

    @Bean
    IngestKnowledgeUseCase ingestKnowledgeUseCase(KnowledgeStorePort knowledgeStorePort) {
        return new KnowledgeIngestionService(knowledgeStorePort);
    }

    @Bean
    AskRagUseCase askRagUseCase(KnowledgeStorePort knowledgeStorePort, RagModelPort ragModelPort) {
        return new AskRagService(knowledgeStorePort, ragModelPort);
    }
}
