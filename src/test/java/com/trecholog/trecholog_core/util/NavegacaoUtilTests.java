package com.trecholog.trecholog_core.util;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class NavegacaoUtilTests {

    @Test
    void deveGerarLinkComLatitudeAntesDeLongitudeECoordenadasCodificadas() {
        assertThat(NavegacaoUtil.link(-23.55, -46.63))
                .isEqualTo("https://www.google.com/maps/dir/?api=1&destination=-23.55%2C-46.63&travelmode=driving");
    }

    @Test
    void naoDeveGerarDestinoParaCoordenadasAusentesOuInvalidas() {
        assertThat(NavegacaoUtil.link(null, -46.63)).isNull();
        assertThat(NavegacaoUtil.link(91.0, -46.63)).isNull();
        assertThat(NavegacaoUtil.link(0.0, Double.NaN)).isNull();
    }
}
