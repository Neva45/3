package edu.platform.enrollment.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
@EnableConfigurationProperties(CatalogProperties.class) // Включаем валидацию
public class WebClientConfig {

    @Bean
    public WebClient catalogWebClient(WebClient.Builder builder, CatalogProperties properties) {
        return builder.baseUrl(properties.baseUrl()).build();
    }
}