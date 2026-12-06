package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.importing.ProblemaImportacaoResponse;
import com.trecholog.trecholog_core.exception.ImportacaoException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static com.trecholog.trecholog_core.support.ArquivoRotaFixture.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValidacaoRotaShopeeServiceTests {

    private final LeituraRotaService leitura = new LeituraRotaService();
    private final ValidacaoRotaShopeeService service = new ValidacaoRotaShopeeService();

    @Test
    void deveAceitarRegistroCompletoSemAvisos() {
        var dados = service.validar(leitura.ler(csv(LINHA_VALIDA)));
        assertThat(dados.identificadorOriginal()).isEqualTo("AT001");
        assertThat(dados.avisos()).isEmpty();
    }

    @Test
    void devePreservarSequenciaEParadaAusentesComAvisos() {
        var dados = service.validar(leitura.ler(csv(LINHA_VALIDA.replace("AT001,1,8", "AT001,-,"))));
        assertThat(dados.linhas().getFirst().valores())
                .containsEntry("Sequence", "-").containsEntry("Stop", "");
        assertThat(dados.avisos()).extracting(ProblemaImportacaoResponse::campo)
                .containsExactly("Sequence", "Stop");
    }

    @ParameterizedTest
    @ValueSource(strings = {"91", "NaN", "Infinity", "abc", "-", ""})
    void devePreservarCoordenadasInvalidasParaCorrecao(String latitude) {
        var dados = service.validar(leitura.ler(csv(LINHA_VALIDA.replace("-23.5500000", latitude))));
        assertThat(dados.linhas()).hasSize(1);
        assertThat(dados.linhas().getFirst().valores()).containsEntry("Latitude", latitude);
        assertThat(dados.avisos()).extracting(ProblemaImportacaoResponse::campo).contains("Latitude/Longitude");
    }

    @ParameterizedTest
    @ValueSource(strings = {"181", "NaN", "Infinity", "-"})
    void deveSinalizarLongitudeInvalida(String longitude) {
        var dados = service.validar(leitura.ler(csv(LINHA_VALIDA.replace("-46.6300000", longitude))));
        assertThat(dados.avisos()).extracting(ProblemaImportacaoResponse::campo).contains("Latitude/Longitude");
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "1.5", "abc", "2147483648"})
    void deveSinalizarSequenciaInvalidaSemDescartarRegistro(String sequencia) {
        var dados = service.validar(leitura.ler(csv(LINHA_VALIDA.replace("AT001,1,", "AT001," + sequencia + ","))));
        assertThat(dados.linhas().getFirst().valores()).containsEntry("Sequence", sequencia);
        assertThat(dados.avisos()).extracting(ProblemaImportacaoResponse::campo).contains("Sequence");
    }

    @Test
    void deveIdentificarCodigosDuplicadosSemDependerDeStopOuSequence() {
        var arquivo = csv(LINHA_VALIDA, LINHA_VALIDA.replace("BR001", " br001 ").replace("AT001,1,8", "AT001,9,15"));
        assertThatThrownBy(() -> service.validar(leitura.ler(arquivo)))
                .isInstanceOfSatisfying(ImportacaoException.class, exception -> {
                    assertThat(exception.getProblemas()).hasSize(1);
                    assertThat(exception.getProblemas().getFirst().linha()).isEqualTo(3);
                    assertThat(exception.getProblemas().getFirst().mensagem()).contains("linha 2");
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "-", "BR 001", "@BR001"})
    void deveRejeitarCodigoAusenteOuInvalido(String codigo) {
        assertThatThrownBy(() -> service.validar(leitura.ler(csv(LINHA_VALIDA.replace("BR001", codigo)))))
                .isInstanceOfSatisfying(ImportacaoException.class, exception ->
                        assertThat(exception.getProblemas()).extracting(ProblemaImportacaoResponse::campo).contains("SPX TN"));
    }

    @Test
    void deveRejeitarRotasMisturadas() {
        var linhas = leitura.ler(csv(LINHA_VALIDA, LINHA_VALIDA.replace("AT001", "AT002").replace("BR001", "BR002")));
        assertThatThrownBy(() -> service.validar(linhas))
                .isInstanceOfSatisfying(ImportacaoException.class, exception ->
                        assertThat(exception.getProblemas()).extracting(ProblemaImportacaoResponse::campo).contains("AT ID"));
    }

    @Test
    void deveRejeitarRegistroSemEnderecoNemCoordenadasValidas() {
        var linhas = leitura.ler(csv("AT001,-,-,BR001,,Centro,São Paulo,01001-000,-,-"));
        assertThatThrownBy(() -> service.validar(linhas))
                .isInstanceOfSatisfying(ImportacaoException.class, exception ->
                        assertThat(exception.getProblemas()).extracting(ProblemaImportacaoResponse::campo)
                                .contains("Destination Address"));
    }

    @Test
    void deveAceitarEnderecoAusenteSeCoordenadasForemValidas() {
        var dados = service.validar(leitura.ler(csv("AT001,1,1,BR001,,Centro,São Paulo,01001-000,-23.55,-46.63")));
        assertThat(dados.avisos()).extracting(ProblemaImportacaoResponse::campo).contains("Destination Address");
    }
}
