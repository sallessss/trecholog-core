package com.trecholog.trecholog_core.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(NominatimProperties.class)
public class NominatimConfig {

    @Bean
    RestClient nominatimRestClient(NominatimProperties properties) {
        var httpClient = HttpClient.newBuilder().connectTimeout(properties.timeoutConexao())
                .followRedirects(HttpClient.Redirect.NEVER).build();
        var factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(properties.timeoutLeitura());
        return RestClient.builder().requestFactory(factory).build();
    }
}
