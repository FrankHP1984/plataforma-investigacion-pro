package com.research.experimentplatform.mcp.config;

import com.research.experimentplatform.mcp.auth.CurrentPlatformKeyResolver;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(PlatformProperties.class)
public class PlatformClientConfig {

    @Bean
    public RestClient platformRestClient(PlatformProperties properties, CurrentPlatformKeyResolver keyResolver) {
        return RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestInterceptor((request, body, execution) -> {
                    request.getHeaders().set("Authorization", "Bearer " + keyResolver.get());
                    return execution.execute(request, body);
                })
                .build();
    }
}
