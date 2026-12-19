package com.rhribeiro.poc.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
public class TestEmbeddingConfiguration {
    @Bean
    @Primary
    ControllableEmbeddingModel controllableEmbeddingModel() {
        return new ControllableEmbeddingModel();
    }
}
