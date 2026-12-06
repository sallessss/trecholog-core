package com.trecholog.trecholog_core.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;

@ConfigurationProperties("integracoes.osrm")
public record OsrmProperties(boolean habilitado, URI urlBase, String userAgent, String perfil,
                             Duration timeoutConexao, Duration timeoutLeitura, Duration intervaloRequisicoes,
                             int maxCoordenadasPorConsulta, int maxDestinos, int maxIteracoesMelhoria) {

    public OsrmProperties {
        perfil = perfil == null ? "driving" : perfil;
        timeoutConexao = timeoutConexao == null ? Duration.ofSeconds(3) : timeoutConexao;
        timeoutLeitura = timeoutLeitura == null ? Duration.ofSeconds(10) : timeoutLeitura;
        intervaloRequisicoes = intervaloRequisicoes == null ? Duration.ofSeconds(1) : intervaloRequisicoes;
        if (perfil.length() > 255 || !perfil.matches("[a-zA-Z0-9_-]+") || timeoutConexao.isNegative() || timeoutConexao.isZero()
                || timeoutLeitura.isNegative() || timeoutLeitura.isZero() || intervaloRequisicoes.isNegative()) {
            throw new IllegalArgumentException("Perfil e tempos do OSRM inválidos.");
        }
        if (maxCoordenadasPorConsulta < 2 || maxCoordenadasPorConsulta > 1000
                || maxDestinos < 1 || maxDestinos > 1000 || maxIteracoesMelhoria < 1 || maxIteracoesMelhoria > 1000) {
            throw new IllegalArgumentException("Configure limites válidos de coordenadas, destinos e iterações do OSRM.");
        }
        if (habilitado && (urlBase == null || urlBase.getHost() == null
                || !("https".equals(urlBase.getScheme()) || "http".equals(urlBase.getScheme()))
                || urlBase.getUserInfo() != null || urlBase.getQuery() != null || urlBase.getFragment() != null
                || userAgent == null || userAgent.isBlank())) {
            throw new IllegalArgumentException("Configure OSRM_BASE_URL e OSRM_USER_AGENT para habilitar a integração.");
        }
    }

    public String provedor() {
        return urlBase == null ? null : urlBase.toString().replaceAll("/+$", "");
    }
}
