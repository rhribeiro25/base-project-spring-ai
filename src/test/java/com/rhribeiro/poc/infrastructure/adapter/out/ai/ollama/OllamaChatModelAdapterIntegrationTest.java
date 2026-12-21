package com.rhribeiro.poc.infrastructure.adapter.out.ai.ollama;

import com.rhribeiro.poc.support.TestVectorStoreConfiguration;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestVectorStoreConfiguration.class)
@ActiveProfiles("test")
class OllamaChatModelAdapterIntegrationTest {
    private static final AtomicInteger UPSTREAM_STATUS = new AtomicInteger(200);
    private static final AtomicReference<String> REQUEST = new AtomicReference<>();
    private static final List<String> REQUESTS = new CopyOnWriteArrayList<>();
    private static final AtomicReference<String> ANSWER = new AtomicReference<>("Hello Renan");
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpServer OLLAMA = createServer();

    @Value("${local.server.port}")
    private int port;
    private RestClient client;

    private static HttpServer createServer() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/api/chat", exchange -> {
                String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                REQUEST.set(request);
                REQUESTS.add(request);
                String body = """
                        {"model":"qwen3:4b","message":{"role":"assistant","content":%s},
                         "done":true,"done_reason":"stop","prompt_eval_count":3,"eval_count":2}
                        """.formatted(JSON.writeValueAsString(ANSWER.get()));
                if (UPSTREAM_STATUS.get() != 200) {
                    body = "{\"error\":\"Internal provider details\"}";
                }
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(UPSTREAM_STATUS.get(), bytes.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(bytes);
                }
            });
            server.start();
            return server;
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    @DynamicPropertySource
    static void ollamaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.ollama.base-url", () -> "http://127.0.0.1:" + OLLAMA.getAddress().getPort());
    }

    @BeforeEach
    void setUp() {
        ANSWER.set("Hello Renan");
        UPSTREAM_STATUS.set(200);
        REQUEST.set(null);
        REQUESTS.clear();
        client = RestClient.builder().baseUrl("http://127.0.0.1:" + port).build();
    }

    @AfterAll
    static void stopServer() {
        OLLAMA.stop(0);
    }

    @Test
    void sendsPromptThroughRealSpringAiClientAndReturnsAnswer() {
        String response = client.post().uri("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Hello\"}").retrieve().body(String.class);
        assertThat(response).contains("\"answer\":\"Hello Renan\"");
        assertThat(REQUEST.get()).contains(
                "Hello",
                "No additional context was provided.",
                "Base Project Assistant",
                "precise and reliable assistant",
                "REFERENCE_CONTEXT_BEGIN",
                "USER_QUESTION_BEGIN",
                "concise, practical, and explicit about uncertainty",
                "\"role\":\"system\"",
                "\"role\":\"user\"",
                "qwen3:4b",
                "\"stream\":false",
                "\"tools\":[]");
    }

    @Test
    void shouldSendOptionalContextInsideBoundedUserPrompt() {
        client.post().uri("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"message":"Which plan applies?","context":"Customer tier: premium"}
                        """).retrieve().body(String.class);

        assertThat(REQUEST.get()).contains(
                "REFERENCE_CONTEXT_BEGIN",
                "Customer tier: premium",
                "REFERENCE_CONTEXT_END",
                "USER_QUESTION_BEGIN",
                "Which plan applies?",
                "USER_QUESTION_END");
    }

    @Test
    void retainsIsolatesAndClearsConversationMemory() {
        ANSWER.set("Nice to meet you, Renan");
        client.post().uri("/api/v1/chat/conversations/memory-integration-a")
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"My name is Renan\"}").retrieve().body(String.class);

        ANSWER.set("Your name is Renan");
        client.post().uri("/api/v1/chat/conversations/memory-integration-a")
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"What is my name?\"}").retrieve().body(String.class);

        assertThat(REQUESTS).hasSize(2);
        assertThat(REQUESTS.get(1)).contains(
                "My name is Renan", "Nice to meet you, Renan", "What is my name?");

        client.post().uri("/api/v1/chat/conversations/memory-integration-b")
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"What is my name?\"}").retrieve().body(String.class);
        assertThat(REQUESTS.get(2))
                .contains("What is my name?")
                .doesNotContain("My name is Renan", "Nice to meet you, Renan");

        client.delete().uri("/api/v1/chat/conversations/memory-integration-a")
                .retrieve().toBodilessEntity();
        client.post().uri("/api/v1/chat/conversations/memory-integration-a")
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Do you still know my name?\"}").retrieve().body(String.class);
        assertThat(REQUESTS.get(3))
                .contains("Do you still know my name?")
                .doesNotContain("My name is Renan", "Nice to meet you, Renan");
    }

    @Test
    void convertsModelJsonToStructuredApiResponse() {
        ANSWER.set("""
                {"answer":"SOLID improves maintainability",\
                "keyPoints":["Keep responsibilities focused","Depend on abstractions"]}
                """);

        String response = client.post().uri("/api/v1/chat/structured").contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Explain SOLID\"}").retrieve().body(String.class);

        assertThat(response)
                .contains("\"answer\":\"SOLID improves maintainability\"")
                .contains("\"keyPoints\":[\"Keep responsibilities focused\",\"Depend on abstractions\"]");
        assertThat(REQUEST.get()).contains("answer", "keyPoints", "JSON");
        assertThat(REQUEST.get()).contains("\"tools\":[]");
    }

    @Test
    void rejectsModelOutputThatDoesNotMatchStructuredResponse() {
        ANSWER.set("This is not JSON");

        assertThatThrownBy(() -> client.post().uri("/api/v1/chat/structured")
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Explain SOLID\"}").retrieve().body(String.class))
                .isInstanceOf(HttpServerErrorException.BadGateway.class);
    }

    @Test
    void rejectsEmptyProviderResponse() {
        ANSWER.set("");
        assertThatThrownBy(() -> client.post().uri("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Hello\"}").retrieve().body(String.class))
                .isInstanceOf(HttpServerErrorException.BadGateway.class);
    }

    @Test
    void translatesUpstreamFailureToBadGateway() {
        UPSTREAM_STATUS.set(503);
        assertThatThrownBy(() -> client.post().uri("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Hello\"}").retrieve().body(String.class))
                .isInstanceOfSatisfying(HttpServerErrorException.BadGateway.class,
                        exception -> assertThat(exception.getResponseBodyAsString())
                                .contains("AI provider unavailable").doesNotContain("Internal provider details"));
    }

    @Test
    void exposesApplicationHealth() {
        assertThat(client.get().uri("/actuator/health").retrieve().body(String.class))
                .contains("\"status\":\"UP\"");
    }

    @Test
    void servesSourceOpenApiContract() {
        assertThat(client.get().uri("/openapi/chat-api.yaml").retrieve().body(String.class))
                .contains("openapi: 3.0.3", "/api/v1/chat:", "ChatRequest:");
    }

    @Test
    void exposesSwaggerUi() {
        assertThat(client.get().uri("/swagger-ui/index.html").retrieve().body(String.class))
                .contains("<title>Swagger UI</title>");
        assertThat(client.get().uri("/v3/api-docs/swagger-config").retrieve().body(String.class))
                .contains("\"url\":\"/openapi/chat-api.yaml\"");
    }
}
