package com.trecholog.trecholog_core.util;

import com.trecholog.trecholog_core.dto.geocoding.ConsultaGeocodificacao;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ChaveGeocodificacaoUtilTests {

    @Test
    void naoDeveCompartilharCacheEntreProvedoresImoveisOuBairrosDiferentes() {
        var consulta = new ConsultaGeocodificacao("rua x", "120", "sao paulo", "sp", "01001000", "centro");
        String chave = ChaveGeocodificacaoUtil.gerar(consulta, "http://localhost:8081");

        assertThat(chave).hasSize(64).isEqualTo(ChaveGeocodificacaoUtil.gerar(consulta, "http://localhost:8081"));
        assertThat(chave).isNotEqualTo(ChaveGeocodificacaoUtil.gerar(consulta, "http://localhost:8082"));
        assertThat(chave).isNotEqualTo(ChaveGeocodificacaoUtil.gerar(
                new ConsultaGeocodificacao("rua x", "121", "sao paulo", "sp", "01001000", "centro"), "http://localhost:8081"));
        assertThat(chave).isNotEqualTo(ChaveGeocodificacaoUtil.gerar(
                new ConsultaGeocodificacao("rua x", "120", "sao paulo", "sp", "01001000", "outro bairro"), "http://localhost:8081"));
    }
}
