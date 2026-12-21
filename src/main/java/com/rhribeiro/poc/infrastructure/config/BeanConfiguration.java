package com.rhribeiro.poc.infrastructure.config;

import com.rhribeiro.poc.application.port.in.AskAiUseCase;
import com.rhribeiro.poc.application.port.in.AskAiWithToolsUseCase;
import com.rhribeiro.poc.application.port.in.AskStructuredAiUseCase;
import com.rhribeiro.poc.application.port.in.AssistantCapabilitiesUseCase;
import com.rhribeiro.poc.application.port.out.ChatModelPort;
import com.rhribeiro.poc.application.port.out.StructuredChatModelPort;
import com.rhribeiro.poc.application.port.out.ToolCallingChatModelPort;
import com.rhribeiro.poc.application.service.AskAiService;
import com.rhribeiro.poc.application.service.AskAiWithToolsService;
import com.rhribeiro.poc.application.service.AskStructuredAiService;
import com.rhribeiro.poc.application.service.AssistantCapabilitiesService;
import com.rhribeiro.poc.infrastructure.adapter.InfrastructureAdapterMarker;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackageClasses = InfrastructureAdapterMarker.class)
public class BeanConfiguration {
    @Bean
    AskAiUseCase askAiUseCase(ChatModelPort chatModelPort) {
        return new AskAiService(chatModelPort);
    }

    @Bean
    AskStructuredAiUseCase askStructuredAiUseCase(StructuredChatModelPort structuredChatModelPort) {
        return new AskStructuredAiService(structuredChatModelPort);
    }

    @Bean
    AskAiWithToolsUseCase askAiWithToolsUseCase(ToolCallingChatModelPort toolCallingChatModelPort) {
        return new AskAiWithToolsService(toolCallingChatModelPort);
    }

    @Bean
    AssistantCapabilitiesUseCase assistantCapabilitiesUseCase(Clock clock) {
        return new AssistantCapabilitiesService(clock);
    }

    @Bean
    Clock systemClock() {
        return Clock.systemUTC();
    }
}
