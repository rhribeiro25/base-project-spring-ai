package com.rhribeiro.poc.infrastructure.adapter.in.mcp.transport;

import com.rhribeiro.poc.support.TestVectorStoreConfiguration;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "server.shutdown=immediate")
@Import(TestVectorStoreConfiguration.class)
@ActiveProfiles("test")
class McpServerIntegrationTest {
    @LocalServerPort
    private int port;

    @Test
    void negotiatesProtocolAndExposesOnlyBoundedReadOnlyTools() {
        try (var client = client()) {
            var initialization = client.initialize();
            var tools = client.listTools().tools();

            assertThat(initialization.serverInfo().name()).isEqualTo("base-project-spring-ai");
            assertThat(tools).extracting(McpSchema.Tool::name)
                    .containsExactlyInAnyOrder("calculate_arithmetic", "get_current_date");
            assertThat(tools).allSatisfy(tool -> {
                assertThat(tool.description()).isNotBlank();
                assertThat(tool.inputSchema()).containsKeys("type", "properties", "required");
                assertThat(tool.outputSchema()).isNotEmpty();
                assertThat(tool.annotations().readOnlyHint()).isTrue();
                assertThat(tool.annotations().destructiveHint()).isFalse();
                assertThat(tool.annotations().idempotentHint()).isTrue();
                assertThat(tool.annotations().openWorldHint()).isFalse();
            });
        }
    }

    @Test
    void callsToolOverStreamableHttpAndReturnsStructuredResult() {
        try (var client = client()) {
            client.initialize();

            var result = client.callTool(new McpSchema.CallToolRequest(
                    "calculate_arithmetic",
                    Map.of("left", 12.5, "operation", "MULTIPLY", "right", 4),
                    null));

            assertThat(result.isError()).isFalse();
            assertThat(result.structuredContent()).isEqualTo(Map.of("value", "50"));
        }
    }

    @Test
    void rejectsArgumentsThatDoNotMatchDiscoveredSchema() {
        try (var client = client()) {
            client.initialize();

            var result = client.callTool(new McpSchema.CallToolRequest(
                    "calculate_arithmetic",
                    Map.of("left", 12.5, "operation", "MULTIPLY"),
                    null));

            assertThat(result.isError()).isTrue();
            assertToolError(result, "MCP_INVALID_PARAMETER", "Parameter 'right' is required");
        }
    }

    @Test
    void returnsActionableToolErrorWithoutBreakingSession() {
        try (var client = client()) {
            client.initialize();

            var rejected = client.callTool(new McpSchema.CallToolRequest(
                    "calculate_arithmetic",
                    Map.of("left", 1, "operation", "DIVIDE", "right", 0),
                    null));
            var recovered = client.callTool(new McpSchema.CallToolRequest(
                    "calculate_arithmetic",
                    Map.of("left", 1, "operation", "ADD", "right", 2),
                    null));

            assertThat(rejected.isError()).isTrue();
            assertToolError(
                    rejected,
                    "CAPABILITY_DIVISION_BY_ZERO",
                    "right must not be zero when operation is DIVIDE");
            assertThat(recovered.isError()).isFalse();
            assertThat(recovered.structuredContent()).isEqualTo(Map.of("value", "3"));
        }
    }

    @Test
    void rejectsUntrustedOriginAtHttpSecurityLayer() throws Exception {
        var request = baseRequest()
                .header("Origin", "https://attacker.example")
                .header("X-Trace-Id", "http-security-trace")
                .POST(HttpRequest.BodyPublishers.ofString(initializeRequest(1)))
                .build();

        HttpResponse<String> response;
        try (var http = HttpClient.newHttpClient()) {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        }

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.headers().firstValue("X-Trace-Id"))
                .contains("http-security-trace");
        assertThat(response.body()).contains("Invalid Origin header");
        assertThat(response.body()).doesNotContain("jsonrpc");
    }

    @Test
    void reportsUnknownMcpMethodAsJsonRpcError() throws Exception {
        try (var http = HttpClient.newHttpClient()) {
            var initialized = http.send(
                    baseRequest()
                            .POST(HttpRequest.BodyPublishers.ofString(initializeRequest(1)))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            String sessionId = initialized.headers().firstValue("mcp-session-id").orElseThrow();

            var unknownMethod = baseRequest()
                    .timeout(Duration.ofSeconds(5))
                    .header("mcp-session-id", sessionId)
                    .header("X-Trace-Id", "protocol-trace")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"unsupported/method\",\"params\":{}}"))
                    .build();
            var response = http.send(unknownMethod, HttpResponse.BodyHandlers.ofInputStream());
            String payload;
            try (var input = response.body();
                    var reader = new BufferedReader(new InputStreamReader(input))) {
                payload = reader.lines()
                        .filter(line -> line.startsWith("data:"))
                        .findFirst()
                        .orElseThrow();
            }

            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.headers().firstValue("X-Trace-Id")).contains("protocol-trace");
            assertThat(payload)
                .contains("\"jsonrpc\":\"2.0\"")
                .contains("\"code\":-32601")
                .containsIgnoringCase("method not found");

            var deleted = http.send(
                    baseRequest()
                            .header("mcp-session-id", sessionId)
                            .DELETE()
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(deleted.statusCode()).isEqualTo(200);
        }
    }

    private HttpRequest.Builder baseRequest() {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/mcp"))
                .header("Accept", "application/json, text/event-stream")
                .header("Content-Type", "application/json");
    }

    private static String initializeRequest(int id) {
        return """
                {"jsonrpc":"2.0","id":%d,"method":"initialize","params":{
                  "protocolVersion":"2025-11-25",
                  "capabilities":{},
                  "clientInfo":{"name":"error-contract-test","version":"1.0.0"}
                }}
                """.formatted(id);
    }

    private static void assertToolError(
            McpSchema.CallToolResult result, String code, String messageFragment) {
        assertThat(result.content())
                .filteredOn(McpSchema.TextContent.class::isInstance)
                .map(McpSchema.TextContent.class::cast)
                .extracting(McpSchema.TextContent::text)
                .anySatisfy(text -> assertThat(text).contains(code, messageFragment, "traceId"));
    }

    private McpSyncClient client() {
        var transport = HttpClientStreamableHttpTransport
                .builder("http://127.0.0.1:" + port + "/mcp")
                .build();
        return McpClient.sync(transport).build();
    }
}
