package com.rhribeiro.poc.infrastructure.adapter.out.ai.ollama;

import com.rhribeiro.poc.support.TestVectorStoreConfiguration;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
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
import org.springframework.web.client.RestClient;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestVectorStoreConfiguration.class)
@ActiveProfiles("test")
class OllamaToolCallingChatModelAdapterIntegrationTest {
    private static final List<String> REQUESTS = new CopyOnWriteArrayList<>();
    private static final HttpServer OLLAMA = createServer();

    @Value("${local.server.port}")
    private int port;
    private RestClient client;

    private static HttpServer createServer() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/api/chat", exchange -> {
                String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                REQUESTS.add(request);
                String body = request.contains("\"role\":\"tool\"") ? finalAnswer() : calculateToolCall();
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, bytes.length);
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

    private static String calculateToolCall() {
        return """
                {"model":"qwen3:4b","message":{"role":"assistant","content":"","tool_calls":[
                  {"function":{"name":"calculate","arguments":{
                    "left":12,"operation":"MULTIPLY","right":4
                  }}}
                ]},"done":true,"done_reason":"stop","prompt_eval_count":3,"eval_count":2}
                """;
    }

    private static String finalAnswer() {
        return """
                {"model":"qwen3:4b","message":{"role":"assistant","content":"The result is 48."},
                 "done":true,"done_reason":"stop","prompt_eval_count":3,"eval_count":2}
                """;
    }

    @DynamicPropertySource
    static void ollamaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.ollama.base-url", () -> "http://127.0.0.1:" + OLLAMA.getAddress().getPort());
    }

    @BeforeEach
    void setUp() {
        REQUESTS.clear();
        client = RestClient.builder().baseUrl("http://127.0.0.1:" + port).build();
    }

    @AfterAll
    static void stopServer() {
        OLLAMA.stop(0);
    }

    @Test
    void executesReadOnlyToolAndReturnsFinalModelAnswer() {
        String response = client.post().uri("/api/v1/chat/tools").contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"What is 12 multiplied by 4?\"}").retrieve().body(String.class);

        assertThat(response).contains("\"answer\":\"The result is 48.\"");
        assertThat(REQUESTS).hasSize(2);
        assertThat(REQUESTS.getFirst()).contains(
                "\"tools\":",
                "\"name\":\"calculate\"",
                "\"name\":\"currentDate\"",
                "exact arithmetic is required",
                "IANA time zone");
        assertThat(REQUESTS.getLast()).contains(
                "\"role\":\"tool\"",
                "Calculation result: 48");
    }
}
