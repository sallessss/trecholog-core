package com.trecholog.trecholog_core.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OsrmPropertiesTests {

    @Test
    void deveAceitarIntegracaoDesabilitadaSemServidor() {
        var properties = new OsrmProperties(false, null, null, null, null, null, null, 100, 300, 100);
        assertThat(properties.perfil()).isEqualTo("driving");
        assertThat(properties.timeoutLeitura()).isEqualTo(Duration.ofSeconds(10));
    }

    @ParameterizedTest
    @ValueSource(strings = {"file:///tmp/osrm", "/table", "https://user:senha@example.com",
            "https://example.com?chave=abc", "https://example.com#fragmento"})
    void deveRejeitarUrlInvalidaOuComCredenciais(String url) {
        assertThatThrownBy(() -> new OsrmProperties(true, URI.create(url), "Trecholog", "driving",
                null, null, null, 100, 300, 100)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void deveRejeitarLimitesQueImpedemDivisaoSeguraDaMatriz() {
        assertThatThrownBy(() -> new OsrmProperties(false, null, null, null, null, null, null, 1, 300, 100))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OsrmProperties(false, null, null, null, null, null, null, 100, 1001, 100))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void deveRejeitarPerfilQueAltereOCaminhoDaRequisicao() {
        assertThatThrownBy(() -> new OsrmProperties(true, URI.create("http://localhost:8081"), "Trecholog",
                "../route", null, null, null, 100, 300, 100)).isInstanceOf(IllegalArgumentException.class);
    }
}
