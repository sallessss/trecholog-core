package com.trecholog.trecholog_core.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class CoordenadasUtilTests {

    @Test
    void deveInterpretarVirgulaDecimalEEspacosSemAlterarValoresOriginais() {
        String latitude = " -23,55 ";
        var coordenada = CoordenadasUtil.interpretar(latitude, " -46.63 ").orElseThrow();

        assertThat(coordenada.latitude()).isEqualTo(-23.55);
        assertThat(coordenada.longitude()).isEqualTo(-46.63);
        assertThat(latitude).isEqualTo(" -23,55 ");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"-", "abc", "NaN", "Infinity", "181", "-181"})
    void deveRejeitarCoordenadasAusentesInvalidasOuForaDosLimites(String valor) {
        assertThat(CoordenadasUtil.interpretar(valor, "0")).isEmpty();
        assertThat(CoordenadasUtil.interpretar("0", valor)).isEmpty();
    }

    @Test
    void deveRespeitarLimitesEspecificosDeLatitudeELongitude() {
        assertThat(CoordenadasUtil.interpretar("90", "180")).isPresent();
        assertThat(CoordenadasUtil.interpretar("-90", "-180")).isPresent();
        assertThat(CoordenadasUtil.interpretar("90.01", "0")).isEmpty();
        assertThat(CoordenadasUtil.interpretar("0", "180.01")).isEmpty();
    }
}
