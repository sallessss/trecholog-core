package com.trecholog.trecholog_core.mapper;

import com.trecholog.trecholog_core.enums.StatusGeocodificacao;
import com.trecholog.trecholog_core.model.DestinoFisico;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GeocodificacaoMapperTests {

    @Test
    void devePrepararCamposAusentesSemAlterarDestinoPersistido() {
        DestinoFisico destino = new DestinoFisico();
        destino.setLogradouro(" rua x ");
        destino.setNumero(" 120 ");
        destino.setCidade(" sao paulo ");

        var consulta = GeocodificacaoMapper.paraConsulta(destino);

        assertThat(consulta.logradouro()).isEqualTo("rua x");
        assertThat(consulta.numero()).isEqualTo("120");
        assertThat(consulta.cidade()).isEqualTo("sao paulo");
        assertThat(consulta.estado()).isEmpty();
        assertThat(consulta.cep()).isEmpty();
        assertThat(consulta.bairro()).isEmpty();
        assertThat(destino.getLogradouro()).isEqualTo(" rua x ");
        assertThat(destino.getEstado()).isNull();
    }

    @Test
    void deveSinalizarCoordenadasInvalidasSemApresentarAtribuicaoDeGeocodificacao() {
        DestinoFisico destino = new DestinoFisico();
        destino.setLatitude(91.0);
        destino.setLongitude(-46.0);

        assertThat(GeocodificacaoMapper.paraResponse(destino).necessitaCorrecao()).isTrue();
        assertThat(GeocodificacaoMapper.paraResponse(destino).atribuicao()).isNull();
        assertThat(GeocodificacaoMapper.paraResultado(destino).coordenada()).isNull();
    }

    @Test
    void devePreservarAtribuicaoParaResultadoGeocodificado() {
        DestinoFisico destino = new DestinoFisico();
        destino.setLatitude(-23.55);
        destino.setLongitude(-46.63);
        destino.setStatusGeocodificacao(StatusGeocodificacao.GEOCODIFICADO);

        var response = GeocodificacaoMapper.paraResponse(destino);

        assertThat(response.necessitaCorrecao()).isFalse();
        assertThat(response.atribuicao()).contains("OpenStreetMap", "ODbL");
        assertThat(GeocodificacaoMapper.paraResultado(destino).coordenada().latitude()).isEqualTo(-23.55);
    }
}
