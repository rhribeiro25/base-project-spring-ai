package com.rhribeiro.poc.infrastructure.config;

import com.rhribeiro.poc.application.port.in.AskRagUseCase;
import com.rhribeiro.poc.application.port.in.IngestKnowledgeUseCase;
import com.rhribeiro.poc.application.port.out.KnowledgeStorePort;
import com.rhribeiro.poc.application.port.out.RagModelPort;
import com.rhribeiro.poc.application.service.AskRagService;
import com.rhribeiro.poc.application.service.KnowledgeIngestionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class RagConfiguration {
    @Bean
    IngestKnowledgeUseCase ingestKnowledgeUseCase(KnowledgeStorePort knowledgeStorePort) {
        return new KnowledgeIngestionService(knowledgeStorePort);
    }

    @Bean
    AskRagUseCase askRagUseCase(KnowledgeStorePort knowledgeStorePort, RagModelPort ragModelPort) {
        return new AskRagService(knowledgeStorePort, ragModelPort);
    }
}
