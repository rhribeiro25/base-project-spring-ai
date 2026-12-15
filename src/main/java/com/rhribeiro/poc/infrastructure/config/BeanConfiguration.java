package com.rhribeiro.poc.infrastructure.config;

import com.rhribeiro.poc.application.port.in.AskAiUseCase;
import com.rhribeiro.poc.application.port.in.AskStructuredAiUseCase;
import com.rhribeiro.poc.application.port.out.ChatModelPort;
import com.rhribeiro.poc.application.port.out.StructuredChatModelPort;
import com.rhribeiro.poc.application.service.AskAiService;
import com.rhribeiro.poc.application.service.AskStructuredAiService;
import com.rhribeiro.poc.infrastructure.adapter.InfrastructureAdapterMarker;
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
}
