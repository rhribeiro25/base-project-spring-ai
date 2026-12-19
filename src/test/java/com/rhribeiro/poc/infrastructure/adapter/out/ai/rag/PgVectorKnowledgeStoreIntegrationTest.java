package com.rhribeiro.poc.infrastructure.adapter.out.ai.rag;

import com.rhribeiro.poc.application.exception.AiProviderException;
import com.rhribeiro.poc.application.port.out.KnowledgeStorePort;
import com.rhribeiro.poc.domain.model.KnowledgeDocument;
import com.rhribeiro.poc.domain.model.RagQuestion;
import com.rhribeiro.poc.support.ControllableEmbeddingModel;
import com.rhribeiro.poc.support.TestEmbeddingConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
@Import(TestEmbeddingConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
class PgVectorKnowledgeStoreIntegrationTest {
    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
            "pgvector/pgvector:1.0.0-pg18-trixie@sha256:63e9cea029fb69c2afb405eadc3e39e40d0619028d7745d203c04fd3352d3f2d")
            .withDatabaseName("ragdb")
            .withUsername("rag")
            .withPassword("rag");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.ai.vectorstore.type", () -> "pgvector");
    }

    @Autowired
    private KnowledgeStorePort knowledgeStore;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ControllableEmbeddingModel embeddingModel;

    @BeforeEach
    void cleanDatabase() {
        embeddingModel.resume();
        jdbcTemplate.update("DELETE FROM vector_store");
    }

    @Test
    void migrationCreatesA768DimensionHnswCosineIndex() {
        String vectorType = jdbcTemplate.queryForObject("""
                SELECT format_type(attribute.atttypid, attribute.atttypmod)
                FROM pg_attribute attribute
                JOIN pg_class table_definition ON table_definition.oid = attribute.attrelid
                WHERE table_definition.relname = 'vector_store'
                  AND attribute.attname = 'embedding'
                """, String.class);
        String indexDefinition = jdbcTemplate.queryForObject("""
                SELECT indexdef
                FROM pg_indexes
                WHERE tablename = 'vector_store'
                  AND indexname = 'vector_store_embedding_hnsw_idx'
                """, String.class);

        assertThat(vectorType).isEqualTo("vector(768)");
        assertThat(indexDefinition)
                .containsIgnoringCase("USING hnsw")
                .contains("vector_cosine_ops");
    }

    @Test
    void storesRetrievesAndReplacesKnowledgeInPostgres() {
        knowledgeStore.replace(new KnowledgeDocument(
                "policy", "Refund requests are accepted within thirty days when the receipt is available."));

        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM vector_store", Integer.class)).isOne();
        assertThat(knowledgeStore.search(new RagQuestion("What is the refund policy?")))
                .singleElement()
                .satisfies(chunk -> {
                    assertThat(chunk.source()).isEqualTo("policy");
                    assertThat(chunk.content()).contains("Refund requests");
                });

        knowledgeStore.replace(new KnowledgeDocument(
                "policy", "Warranty service covers manufacturing defects for one full year after purchase."));

        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM vector_store", Integer.class)).isOne();
        assertThat(knowledgeStore.search(new RagQuestion("What is the refund policy?"))).isEmpty();
        assertThat(knowledgeStore.search(new RagQuestion("What does the warranty cover?")))
                .singleElement()
                .satisfies(chunk -> assertThat(chunk.content()).contains("Warranty service"));
    }

    @Test
    void rollsBackSourceDeletionWhenReplacementEmbeddingFails() {
        knowledgeStore.replace(new KnowledgeDocument(
                "policy", "Refund requests are accepted within thirty days when the receipt is available."));
        embeddingModel.fail();

        assertThatThrownBy(() -> knowledgeStore.replace(new KnowledgeDocument(
                "policy", "Warranty service covers manufacturing defects for one full year after purchase.")))
                .isInstanceOf(AiProviderException.class)
                .hasMessage("Knowledge document could not be embedded or stored");

        embeddingModel.resume();
        assertThat(knowledgeStore.search(new RagQuestion("What is the refund policy?")))
                .singleElement()
                .satisfies(chunk -> assertThat(chunk.content()).contains("Refund requests"));
    }

}
