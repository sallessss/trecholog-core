package com.trecholog.trecholog_core.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(OsrmProperties.class)
public class OsrmConfig {

    @Bean
    RestClient osrmRestClient(OsrmProperties properties) {
        var httpClient = HttpClient.newBuilder().connectTimeout(properties.timeoutConexao())
                .followRedirects(HttpClient.Redirect.NEVER).build();
        var factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(properties.timeoutLeitura());
        return RestClient.builder().requestFactory(factory)
                .defaultHeader(HttpHeaders.ACCEPT_ENCODING, "identity").build();
    }
}
