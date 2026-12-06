package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.destination.GrupoDestino;
import com.trecholog.trecholog_core.model.Encomenda;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.trecholog.trecholog_core.support.EncomendaFixture.nova;
import static org.assertj.core.api.Assertions.assertThat;

class IdentificacaoDestinoServiceTests {

    private final IdentificacaoDestinoService service = new IdentificacaoDestinoService(new NormalizacaoEnderecoService());

    @Test
    void deveAgruparMesmoImovelIndependentementeDeSequenceEStop() {
        var primeira = nova("BR001", "R. São João, 120, Apto. 201");
        var segunda = nova("BR002", "rua sao joao 120 apartamento 201");
        primeira.setStopOriginal("1");
        primeira.setSequenceOriginal("8");
        segunda.setStopOriginal("99");
        segunda.setSequenceOriginal("-");
        var grupos = service.identificar(List.of(primeira, segunda));
        assertThat(grupos).hasSize(1);
        assertThat(grupos.getFirst().encomendas()).containsExactly(primeira, segunda);
        assertThat(grupos.getFirst().necessitaRevisao()).isFalse();
    }

    @Test
    void deveManterQuatroNumerosNaMesmaRuaComoQuatroDestinos() {
        var encomendas = List.of(nova("BR001", "Rua X, 1"), nova("BR002", "Rua X, 2"),
                nova("BR003", "Rua X, 127"), nova("BR004", "Rua X, 128"));
        encomendas.forEach(encomenda -> coordenadas(encomenda, "0", "0"));
        assertThat(service.identificar(encomendas)).hasSize(4)
                .allMatch(grupo -> !grupo.necessitaRevisao());
    }

    @Test
    void deveDistinguirCasaApartamentoEBloco() {
        assertThat(service.identificar(List.of(nova("BR001", "Rua X, 120, Casa"),
                nova("BR002", "Rua X, 120, Apartamento 201"), nova("BR003", "Rua X, 120, Bloco B"))))
                .hasSize(3).allMatch(grupo -> !grupo.necessitaRevisao());
    }

    @Test
    void deveDistinguirApartamentosEBlocosDiferentes() {
        assertThat(service.identificar(List.of(nova("BR001", "Rua X, 120, Bloco A, Apartamento 201"),
                nova("BR002", "Rua X, 120, Bloco B, Apartamento 201"),
                nova("BR003", "Rua X, 120, Bloco A, Apartamento 202"))))
                .hasSize(3);
    }

    @Test
    void naoDeveUsarAusenciaDeComplementoComoPonteEntreUnidades() {
        var grupos = service.identificar(List.of(nova("BR001", "Rua X, 120"), nova("BR002", "Rua X, 120"),
                nova("BR003", "Rua X, 120, Apartamento 201"), nova("BR004", "Rua X, 120, Apartamento 202")));
        assertThat(grupos).hasSize(4).allMatch(GrupoDestino::necessitaRevisao);
    }

    @Test
    void deveManterIndividuaisEnderecosSemNumeroMesmoQueIdenticos() {
        assertThat(service.identificar(List.of(nova("BR001", "Rua X, s/n"), nova("BR002", "Rua X, s/n"))))
                .hasSize(2).allMatch(GrupoDestino::necessitaRevisao);
    }

    @Test
    void deveSinalizarBairroCepOuCidadeAusenteSemAdivinharEquivalencia() {
        var primeira = nova("BR001", "Rua X, 120");
        var segunda = nova("BR002", "Rua X, 120");
        segunda.setBairroOriginal("Outro bairro");
        assertThat(service.identificar(List.of(primeira, segunda))).hasSize(2).allMatch(GrupoDestino::necessitaRevisao);
        segunda.setBairroOriginal("Centro");
        segunda.setCepOriginal("01002-000");
        assertThat(service.identificar(List.of(primeira, segunda))).hasSize(2).allMatch(GrupoDestino::necessitaRevisao);
        segunda.setCepOriginal("01001-000");
        segunda.setCidadeOriginal(null);
        assertThat(service.identificar(List.of(primeira, segunda))).hasSize(2).allMatch(GrupoDestino::necessitaRevisao);
    }

    @Test
    void deveDistinguirCidadesEEstadosConhecidosDiferentes() {
        var primeira = nova("BR001", "Rua X, 120");
        var segunda = nova("BR002", "Rua X, 120");
        segunda.setCidadeOriginal("Outra cidade");
        assertThat(service.identificar(List.of(primeira, segunda))).hasSize(2);
        segunda.setCidadeOriginal("São Paulo");
        segunda.setEstadoOriginal("RJ");
        assertThat(service.identificar(List.of(primeira, segunda))).hasSize(2);
    }

    @Test
    void deveRecusarMesmoTextoComCoordenadasDistantes() {
        var primeira = nova("BR001", "Rua X, 120");
        var segunda = nova("BR002", "Rua X, 120");
        coordenadas(primeira, "0", "0");
        coordenadas(segunda, "0", "0.001");
        assertThat(service.identificar(List.of(primeira, segunda))).hasSize(2).allMatch(GrupoDestino::necessitaRevisao);
    }

    @Test
    void naoDeveUnirCadeiaDeCoordenadasQuandoExtremosSaoConflitantes() {
        var primeira = nova("BR001", "Rua X, 120");
        var segunda = nova("BR002", "Rua X, 120");
        var terceira = nova("BR003", "Rua X, 120");
        coordenadas(primeira, "0", "0");
        coordenadas(segunda, "0", "0.0002");
        coordenadas(terceira, "0", "0.0004");
        assertThat(service.identificar(List.of(primeira, segunda, terceira))).hasSize(3)
                .allMatch(GrupoDestino::necessitaRevisao);
    }

    @Test
    void deveAceitarCoordenadasProximasSomenteComIdentidadeTextualSegura() {
        var primeira = nova("BR001", "Rua X, 120");
        var segunda = nova("BR002", "Rua X, 120");
        coordenadas(primeira, "0", "0");
        coordenadas(segunda, "0", "0.0001");
        assertThat(service.identificar(List.of(primeira, segunda))).hasSize(1);
        segunda.setEnderecoOriginal("Rua Y, 120");
        assertThat(service.identificar(List.of(primeira, segunda))).hasSize(2);
    }

    @Test
    void deveAproveitarCoordenadaValidaSemPerderOriginaisDeOutraEncomenda() {
        var primeira = nova("BR001", "Rua X, 120");
        var segunda = nova("BR002", "Rua X, 120");
        coordenadas(segunda, "-23.55", "-46.63");
        var grupos = service.identificar(List.of(primeira, segunda));
        assertThat(grupos).hasSize(1);
        assertThat(grupos.getFirst().latitude()).isEqualTo(-23.55);
        assertThat(primeira.getLatitudeOriginal()).isNull();
    }

    @Test
    void deveSerIndependenteDaOrdemDeEntrada() {
        var primeira = nova("BR001", "Rua X, 120");
        var segunda = nova("BR002", "R. X, 120");
        assertThat(service.identificar(List.of(primeira, segunda)))
                .isEqualTo(service.identificar(List.of(segunda, primeira)));
    }

    private void coordenadas(Encomenda encomenda, String latitude, String longitude) {
        encomenda.setLatitudeOriginal(latitude);
        encomenda.setLongitudeOriginal(longitude);
    }
}
