package com.trecholog.trecholog_core.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NominatimPropertiesTests {

    @Test
    void deveExigirUrlEIdentificacaoQuandoHabilitado() {
        assertThatThrownBy(() -> configurar(null, "Trecholog/1.0", Duration.ofSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> configurar(URI.create("https://nominatim.example"), "", Duration.ofSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"file:///tmp/nominatim", "https://usuario:senha@nominatim.example", "https://nominatim.example?token=segredo"})
    void deveRejeitarConfiguracaoDeUrlIncompativel(String url) {
        assertThatThrownBy(() -> configurar(URI.create(url), "Trecholog/1.0", Duration.ofSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void deveImpedirMaisDeUmaRequisicaoPorSegundoNoServicoPublico() {
        assertThatThrownBy(() -> configurar(URI.create("https://nominatim.openstreetmap.org"),
                "Trecholog/1.0", Duration.ofMillis(999)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private NominatimProperties configurar(URI uri, String identificacao, Duration intervalo) {
        return new NominatimProperties(true, uri, identificacao, Duration.ofSeconds(3), Duration.ofSeconds(5),
                intervalo, Duration.ofHours(1), Duration.ofMinutes(1));
    }
}
