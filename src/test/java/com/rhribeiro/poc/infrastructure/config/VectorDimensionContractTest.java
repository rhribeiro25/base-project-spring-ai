package com.rhribeiro.poc.infrastructure.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;

class VectorDimensionContractTest {
    @Test
    void keepsEmbeddingConfigurationAndDatabaseColumnAt768Dimensions() throws IOException {
        String applicationConfiguration = resource("application.yml");
        String migration = resource("db/migration/V1__create_vector_store.sql");

        assertThat(applicationConfiguration).contains(
                "model: ${OLLAMA_EMBEDDING_MODEL:nomic-embed-text}",
                "dimensions: 768",
                "initialize-schema: false");
        assertThat(migration).contains(
                "embedding vector(768) NOT NULL",
                "USING hnsw (embedding vector_cosine_ops)");
    }

    private static String resource(String path) throws IOException {
        return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
    }
}
