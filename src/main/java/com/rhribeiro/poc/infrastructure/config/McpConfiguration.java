package com.rhribeiro.poc.infrastructure.config;

import com.rhribeiro.poc.infrastructure.adapter.in.mcp.tool.AssistantMcpTools;
import com.rhribeiro.poc.infrastructure.adapter.in.mcp.transport.McpTraceIdResolver;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.transport.DefaultServerTransportSecurityValidator;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.List;
import java.util.Map;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerStreamableHttpProperties;
import org.springframework.ai.mcp.customizer.McpSyncServerCustomizer;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcStreamableServerTransportProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.servlet.function.ServerRequest;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class McpConfiguration {
    private static final String JSON_SCHEMA = "https://json-schema.org/draft/2020-12/schema";

    @Bean
    @Primary
    McpSyncServerCustomizer mcpSyncServerCustomizer() {
        return server -> server.immediateExecution(true).validateToolInputs(false);
    }

    @Bean
    WebMvcStreamableServerTransportProvider webMvcStreamableServerTransportProvider(
            @Qualifier("mcpServerJsonMapper") JsonMapper jsonMapper,
            McpServerStreamableHttpProperties properties,
            McpTraceIdResolver traceIds,
            @Value("${app.mcp.transport.allowed-origins}") List<String> allowedOrigins,
            @Value("${app.mcp.transport.allowed-hosts}") List<String> allowedHosts) {
        var security = DefaultServerTransportSecurityValidator.builder()
                .allowedOrigins(allowedOrigins)
                .allowedHosts(allowedHosts)
                .build();

        return WebMvcStreamableServerTransportProvider.builder()
                .jsonMapper(new JacksonMcpJsonMapper(jsonMapper))
                .mcpEndpoint(properties.getMcpEndpoint())
                .keepAliveInterval(properties.getKeepAliveInterval())
                .disallowDelete(properties.isDisallowDelete())
                .securityValidator(security)
                .contextExtractor(request -> McpTransportContext.create(Map.of(
                        McpTraceIdResolver.CONTEXT_KEY, requestTraceId(request, traceIds))))
                .build();
    }

    @Bean
    List<SyncToolSpecification> assistantMcpToolSpecifications(AssistantMcpTools tools) {
        return List.of(
                SyncToolSpecification.builder()
                        .tool(calculatorTool())
                        .callHandler((exchange, request) ->
                                tools.calculateArithmetic(exchange.transportContext(), request))
                        .build(),
                SyncToolSpecification.builder()
                        .tool(currentDateTool())
                        .callHandler((exchange, request) -> tools.getCurrentDate(exchange.transportContext(), request))
                        .build());
    }

    private static String requestTraceId(ServerRequest request, McpTraceIdResolver traceIds) {
        Object traceId = request.attribute(McpTraceIdResolver.REQUEST_ATTRIBUTE).orElse(null);
        if (traceId instanceof String value) {
            return value;
        }
        return traceIds.resolve(request.headers().firstHeader(McpTraceIdResolver.HEADER));
    }

    private static McpSchema.Tool calculatorTool() {
        return McpSchema.Tool.builder("calculate_arithmetic")
                .description("Calculate exact decimal arithmetic. Use when a request requires addition, subtraction, "
                        + "multiplication, or division rather than an estimated answer. Operands are limited to 100 "
                        + "significant digits and division by zero is rejected.")
                .inputSchema(objectSchema(
                        Map.of(
                                "left", numberProperty("First decimal operand with at most 100 significant digits, for example 12.5"),
                                "operation", Map.of(
                                        "type", "string",
                                        "enum", List.of("ADD", "SUBTRACT", "MULTIPLY", "DIVIDE"),
                                        "description", "Operation to perform: ADD, SUBTRACT, MULTIPLY, or DIVIDE"),
                                "right", numberProperty("Second decimal operand with at most 100 significant digits, for example 4")),
                        List.of("left", "operation", "right")))
                .outputSchema(objectSchema(Map.of("value", Map.of("type", "string")), List.of("value")))
                .annotations(readOnlyAnnotations())
                .build();
    }

    private static McpSchema.Tool currentDateTool() {
        return McpSchema.Tool.builder("get_current_date")
                .description("Get the current calendar date in one IANA time zone. Use for questions asking what date "
                        + "it is today in a specific region; do not use it for time, forecasts, or date arithmetic.")
                .inputSchema(objectSchema(
                        Map.of("zoneId", Map.of(
                                "type", "string",
                                "description", "IANA time-zone identifier up to 64 characters, for example Europe/Dublin")),
                        List.of("zoneId")))
                .outputSchema(objectSchema(
                        Map.of("zoneId", Map.of("type", "string"), "date", Map.of("type", "string")),
                        List.of("zoneId", "date")))
                .annotations(readOnlyAnnotations())
                .build();
    }

    private static Map<String, Object> objectSchema(
            Map<String, Object> properties, List<String> required) {
        return Map.of(
                "$schema", JSON_SCHEMA,
                "type", "object",
                "properties", properties,
                "required", required,
                "additionalProperties", false);
    }

    private static Map<String, Object> numberProperty(String description) {
        return Map.of("type", "number", "description", description);
    }

    private static McpSchema.ToolAnnotations readOnlyAnnotations() {
        return McpSchema.ToolAnnotations.builder()
                .readOnlyHint(true)
                .destructiveHint(false)
                .idempotentHint(true)
                .openWorldHint(false)
                .build();
    }
}
