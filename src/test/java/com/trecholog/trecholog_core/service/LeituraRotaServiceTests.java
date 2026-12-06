package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.exception.ImportacaoException;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static com.trecholog.trecholog_core.support.ArquivoRotaFixture.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LeituraRotaServiceTests {

    private final LeituraRotaService service = new LeituraRotaService();

    @Test
    void devePreservarBomAcentosEspacosAspasEQuebraDeLinhaEmCsv() {
        String texto = "\uFEFF" + CABECALHO.replace(',', ';') + "\r\n"
                + "AT001;-; ;000123BR;\"  Rua São José, 120, \"\"Casa\"\"\nFundos  \";Centro;São Paulo;01001-000;-23,55;-46,63";
        var linhas = service.ler(texto("ROTA.CSV", texto));

        assertThat(linhas).hasSize(1);
        assertThat(linhas.getFirst().linha()).isEqualTo(2);
        assertThat(linhas.getFirst().valores()).containsEntry("Sequence", "-")
                .containsEntry("Stop", " ")
                .containsEntry("SPX TN", "000123BR")
                .containsEntry("Destination Address", "  Rua São José, 120, \"Casa\"\nFundos  ")
                .containsEntry("Latitude", "-23,55");
    }

    @Test
    void deveLerColunasForaDeOrdem() {
        String cabecalho = CABECALHO.replace("AT ID,Sequence", "Sequence,AT ID");
        String linha = LINHA_VALIDA.replace("AT001,1,", "1,AT001,");
        var linhas = service.ler(texto("rota.csv", cabecalho + "\n" + linha));
        assertThat(linhas.getFirst().valores()).containsEntry("AT ID", "AT001").containsEntry("Sequence", "1");
    }

    @Test
    void devePreservarCelulasNumericasETextuaisNoXlsx() throws IOException {
        var linha = service.ler(xlsx()).getFirst();
        assertThat(linha.valores()).containsEntry("SPX TN", "000123BR")
                .containsEntry("Zipcode/Postal code", "01001000")
                .containsEntry("Destination Address", "  Rua São José, 120  ")
                .containsEntry("Latitude", "-23.55000000001")
                .containsEntry("Stop", "");
        assertThat(Double.parseDouble(linha.valores().get("Sequence"))).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"AT ID,Sequence,Stop,SPX TN", "AT ID,AT ID", "coluna desconhecida"})
    void deveRejeitarCabecalhoIncompletoDuplicadoOuDesconhecido(String cabecalho) {
        assertThatThrownBy(() -> service.ler(texto("rota.csv", cabecalho + "\n" + LINHA_VALIDA)))
                .isInstanceOf(ImportacaoException.class);
    }

    @Test
    void deveInformarLinhaFisicaAposCampoComQuebraDeLinha() {
        String primeira = LINHA_VALIDA.replace("Rua São José", "Rua\nSão José");
        assertThatThrownBy(() -> service.ler(csv(primeira, "AT001,2")))
                .isInstanceOfSatisfying(ImportacaoException.class, exception ->
                        assertThat(exception.getProblemas().getFirst().linha()).isEqualTo(4));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "\n", "AT ID,Sequence", CABECALHO})
    void deveRejeitarArquivoSemEncomendas(String conteudo) {
        assertThatThrownBy(() -> service.ler(texto("rota.csv", conteudo)))
                .isInstanceOf(ImportacaoException.class);
    }

    @Test
    void deveRejeitarCsvComAspasNaoFechadas() {
        assertThatThrownBy(() -> service.ler(csv("AT001,1,1,BR001,\"endereco sem fechamento")))
                .isInstanceOf(ImportacaoException.class);
    }

    @Test
    void deveRejeitarCodificacaoInvalidaSemSubstituirCaracteres() {
        var arquivo = new MockMultipartFile("arquivo", "rota.csv", "text/csv", new byte[] {(byte) 0xC3, 0x28});
        assertThatThrownBy(() -> service.ler(arquivo)).isInstanceOf(ImportacaoException.class);
    }

    @Test
    void deveRejeitarFormatoNaoSuportadoOuXlsxCorrompido() {
        assertThatThrownBy(() -> service.ler(texto("rota.xls", LINHA_VALIDA)))
                .isInstanceOf(ImportacaoException.class);
        assertThatThrownBy(() -> service.ler(texto("rota.xlsx", "nao e uma planilha")))
                .isInstanceOf(ImportacaoException.class);
    }

    @Test
    void deveRejeitarArquivoMaiorQueDezMegabytes() {
        var arquivo = new MockMultipartFile("arquivo", "rota.csv", "text/csv", new byte[] {1}) {
            @Override
            public long getSize() {
                return 10L * 1024 * 1024 + 1;
            }
        };
        assertThatThrownBy(() -> service.ler(arquivo))
                .isInstanceOfSatisfying(ImportacaoException.class, exception ->
                        assertThat(exception.getStatus()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE));
    }

    @Test
    void deveRejeitarMaisDeDezMilRegistros() {
        assertThatThrownBy(() -> service.ler(texto("rota.csv", CABECALHO + "\n" + (LINHA_VALIDA + "\n").repeat(10_001))))
                .isInstanceOf(ImportacaoException.class).hasMessageContaining("10.000");
    }

    @Test
    void deveRejeitarFormulasEmXlsx() throws IOException {
        try (var workbook = new XSSFWorkbook(xlsx().getInputStream()); var saida = new ByteArrayOutputStream()) {
            workbook.getSheetAt(0).getRow(1).getCell(1).setCellFormula("1+1");
            workbook.write(saida);
            var arquivo = new MockMultipartFile("arquivo", "rota.xlsx", "application/octet-stream", saida.toByteArray());
            assertThatThrownBy(() -> service.ler(arquivo))
                    .isInstanceOfSatisfying(ImportacaoException.class, exception ->
                            assertThat(exception.getProblemas().getFirst().linha()).isEqualTo(2));
        }
    }

    @Test
    void deveRejeitarPlanilhaComMaisDeUmaAba() throws IOException {
        try (var workbook = new XSSFWorkbook(xlsx().getInputStream()); var saida = new ByteArrayOutputStream()) {
            workbook.createSheet("Outra rota");
            workbook.write(saida);
            var arquivo = new MockMultipartFile("arquivo", "rota.xlsx", "application/octet-stream", saida.toByteArray());
            assertThatThrownBy(() -> service.ler(arquivo)).isInstanceOf(ImportacaoException.class);
        }
    }
}
