package com.trecholog.trecholog_core.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;

@ConfigurationProperties("integracoes.nominatim")
public record NominatimProperties(boolean habilitado, URI urlBase, String userAgent,
                                  Duration timeoutConexao, Duration timeoutLeitura, Duration intervaloRequisicoes,
                                  Duration cacheSemResultado, Duration cacheFalhas) {

    public NominatimProperties {
        timeoutConexao = timeoutConexao == null ? Duration.ofSeconds(3) : timeoutConexao;
        timeoutLeitura = timeoutLeitura == null ? Duration.ofSeconds(5) : timeoutLeitura;
        intervaloRequisicoes = intervaloRequisicoes == null ? Duration.ofSeconds(1) : intervaloRequisicoes;
        cacheSemResultado = cacheSemResultado == null ? Duration.ofHours(1) : cacheSemResultado;
        cacheFalhas = cacheFalhas == null ? Duration.ofMinutes(1) : cacheFalhas;
        if (timeoutConexao.isNegative() || timeoutConexao.isZero() || timeoutLeitura.isNegative()
                || timeoutLeitura.isZero() || intervaloRequisicoes.isNegative()
                || cacheSemResultado.isNegative() || cacheFalhas.isNegative()) {
            throw new IllegalArgumentException("Os tempos do Nominatim devem ser positivos; intervalo e cache podem ser zero.");
        }
        if (habilitado && (urlBase == null || urlBase.getHost() == null
                || !("https".equals(urlBase.getScheme()) || "http".equals(urlBase.getScheme()))
                || urlBase.getUserInfo() != null || urlBase.getQuery() != null || urlBase.getFragment() != null
                || userAgent == null || userAgent.isBlank())) {
            throw new IllegalArgumentException("Configure NOMINATIM_BASE_URL e NOMINATIM_USER_AGENT para habilitar a integração.");
        }
        if (urlBase != null && "nominatim.openstreetmap.org".equalsIgnoreCase(urlBase.getHost())
                && intervaloRequisicoes.compareTo(Duration.ofSeconds(1)) < 0) {
            throw new IllegalArgumentException("O Nominatim público permite no máximo uma requisição por segundo.");
        }
    }

    public String provedor() {
        return urlBase == null || urlBase.getHost() == null ? null : urlBase.toString().replaceAll("/+$", "");
    }
}
