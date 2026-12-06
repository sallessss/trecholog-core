package com.trecholog.trecholog_core.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static com.trecholog.trecholog_core.support.EncomendaFixture.nova;
import static org.assertj.core.api.Assertions.assertThat;

class NormalizacaoEnderecoServiceTests {

    private final NormalizacaoEnderecoService service = new NormalizacaoEnderecoService();

    static Stream<Arguments> enderecos() {
        return Stream.of(
                Arguments.of("R. São João, 00120, Apto. 201", "rua sao joao", "120", "apartamento 201"),
                Arguments.of("Rua São João nº 120 apartamento201", "rua sao joao", "120", "apartamento 201"),
                Arguments.of("Av. Dr. João 120, Bl. B, Ap 201", "avenida doutor joao", "120", "bloco b apartamento 201"),
                Arguments.of("Rua 7 de Setembro, 25", "rua 7 de setembro", "25", ""),
                Arguments.of("Rua 25 de Março 120", "rua 25 de marco", "120", ""),
                Arguments.of("Rua X, 120A", "rua x", "120a", ""),
                Arguments.of("Rua X, 120 A", "rua x", "120a", ""),
                Arguments.of("Rua X 120 Apto201", "rua x", "120", "apartamento 201"),
                Arguments.of("Rua X, numero 120, Casa", "rua x", "120", "casa"));
    }

    @ParameterizedTest
    @MethodSource("enderecos")
    void deveSepararLogradouroNumeroEComplemento(String original, String logradouro, String numero, String complemento) {
        var endereco = service.normalizar(nova("BR001", original));
        assertThat(endereco.logradouro()).isEqualTo(logradouro);
        assertThat(endereco.numero()).isEqualTo(numero);
        assertThat(endereco.complemento()).isEqualTo(complemento);
        assertThat(endereco.seguroParaAgrupar()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Rua X", "Rua 25", "Rua 25 de Março", "Rua X, s/n", "Rua X, 120-122", "Rua X, 120/122"})
    void deveSinalizarNumeroAusenteOuAmbiguoSemConfundirComNomeDaRua(String original) {
        var endereco = service.normalizar(nova("BR001", original));
        assertThat(endereco.seguroParaAgrupar()).isFalse();
        assertThat(endereco.problemas()).isNotEmpty();
    }

    @Test
    void devePreservarOriginaisENormalizarLocalizacaoECoordenadasSeparadamente() {
        var encomenda = nova("BR001", "  R. São João, 120, Apto. 201  ");
        encomenda.setEstadoOriginal("São Paulo");
        encomenda.setLatitudeOriginal("-23,5500000");
        encomenda.setLongitudeOriginal("-46.6300000");
        var endereco = service.normalizar(encomenda);

        assertThat(endereco.cep()).isEqualTo("01001000");
        assertThat(endereco.estado()).isEqualTo("sp");
        assertThat(endereco.latitude()).isEqualTo(-23.55);
        assertThat(endereco.longitude()).isEqualTo(-46.63);
        assertThat(encomenda.getEnderecoOriginal()).isEqualTo("  R. São João, 120, Apto. 201  ");
        assertThat(encomenda.getLatitudeOriginal()).isEqualTo("-23,5500000");
        assertThat(encomenda.getCepOriginal()).isEqualTo("01001-000");
    }

    @Test
    void deveAceitarEstadoAusenteQuandoCidadeECepForemSuficientes() {
        var encomenda = nova("BR001", "Rua X, 120");
        encomenda.setEstadoOriginal(null);
        assertThat(service.normalizar(encomenda).seguroParaAgrupar()).isTrue();
    }

    @Test
    void deveSinalizarLocalizacaoInsuficienteMesmoComCoordenadas() {
        var encomenda = nova("BR001", "Rua X, 120");
        encomenda.setCepOriginal(null);
        encomenda.setEstadoOriginal(null);
        encomenda.setLatitudeOriginal("-23.55");
        encomenda.setLongitudeOriginal("-46.63");
        assertThat(service.normalizar(encomenda).seguroParaAgrupar()).isFalse();
    }

    @Test
    void deveSinalizarComplementoDesconhecido() {
        var endereco = service.normalizar(nova("BR001", "Rua X, 120, próximo à padaria"));
        assertThat(endereco.complemento()).isEqualTo("proximo a padaria");
        assertThat(endereco.seguroParaAgrupar()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"NaN", "Infinity", "91", "abc", ""})
    void deveSinalizarCoordenadasInvalidasSemUtilizarParIncompleto(String latitude) {
        var encomenda = nova("BR001", "Rua X, 120");
        encomenda.setLatitudeOriginal(latitude);
        encomenda.setLongitudeOriginal("-46.63");
        var endereco = service.normalizar(encomenda);
        assertThat(endereco.latitude()).isNull();
        assertThat(endereco.longitude()).isNull();
        assertThat(endereco.problemas()).isNotEmpty();
    }

    @Test
    void deveSinalizarCepOuEstadoInvalidos() {
        var encomenda = nova("BR001", "Rua X, 120");
        encomenda.setCepOriginal("abc01001000");
        assertThat(service.normalizar(encomenda).seguroParaAgrupar()).isFalse();
        encomenda.setCepOriginal("01001000");
        encomenda.setEstadoOriginal("XX");
        assertThat(service.normalizar(encomenda).seguroParaAgrupar()).isFalse();
    }
}
