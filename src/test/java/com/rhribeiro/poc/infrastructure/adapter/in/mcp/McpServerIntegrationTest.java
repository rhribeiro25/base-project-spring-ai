package com.rhribeiro.poc.infrastructure.adapter.in.mcp;

import com.rhribeiro.poc.support.TestVectorStoreConfiguration;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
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
            assertThat(result.content())
                    .filteredOn(McpSchema.TextContent.class::isInstance)
                    .map(McpSchema.TextContent.class::cast)
                    .extracting(McpSchema.TextContent::text)
                    .anySatisfy(text -> assertThat(text).containsIgnoringCase("right"));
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
            assertThat(rejected.content())
                    .filteredOn(McpSchema.TextContent.class::isInstance)
                    .map(McpSchema.TextContent.class::cast)
                    .extracting(McpSchema.TextContent::text)
                    .anySatisfy(text -> assertThat(text).contains("right must not be zero"));
            assertThat(recovered.isError()).isFalse();
            assertThat(recovered.structuredContent()).isEqualTo(Map.of("value", "3"));
        }
    }

    private McpSyncClient client() {
        var transport = HttpClientStreamableHttpTransport
                .builder("http://127.0.0.1:" + port + "/mcp")
                .build();
        return McpClient.sync(transport).build();
    }
}
