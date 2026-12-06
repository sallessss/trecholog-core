package com.trecholog.trecholog_core.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration(proxyBeanMethods = false)
public class SegurancaConfig {

    @Bean
    SecurityFilterChain filtroSeguranca(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.ignoringRequestMatchers(PathPatternRequestMatcher.withDefaults()
                        .matcher(HttpMethod.POST, "/api/rotas/importar"),
                        PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/rotas/{id}/agrupar"),
                        PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/rotas/{id}/geocodificar"),
                        PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/rotas/{id}/otimizar"),
                        PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/rotas/{id}/iniciar"),
                        PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/paradas/{id}/concluir"),
                        PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/paradas/{id}/nao-realizada")))
                .authorizeHttpRequests(autorizacao -> autorizacao
                        .requestMatchers(HttpMethod.GET, "/api/health").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/rotas/importar").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/rotas/{id}/agrupar").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/rotas/{id}/geocodificar").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/rotas/{id}/otimizar").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/rotas/{id}/destinos").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/rotas/{id}/otimizada", "/api/rotas/{id}/progresso").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/rotas/{id}/iniciar").permitAll()
                        .requestMatchers(HttpMethod.PATCH, "/api/paradas/{id}/concluir", "/api/paradas/{id}/nao-realizada").permitAll()
                        .anyRequest().denyAll())
                .build();
    }
}
