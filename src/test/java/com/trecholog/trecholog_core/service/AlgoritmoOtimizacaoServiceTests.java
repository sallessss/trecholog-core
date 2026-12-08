package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.optimization.DestinoOtimizacaoSnapshot;
import com.trecholog.trecholog_core.model.CoordenadaGeografica;
import com.trecholog.trecholog_core.model.MatrizDeslocamento;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class AlgoritmoOtimizacaoServiceTests {

    private final AlgoritmoOtimizacaoService service = new AlgoritmoOtimizacaoService();

    @Test
    void deveConcluirRuaAntesDeSairMesmoQuandoOriginalFragmentadaForMaisRapida() {
        var destinos = List.of(destino(1, "rua x", "Centro", "Cidade"),
                destino(2, "rua y", "Centro", "Cidade"), destino(3, "rua x", "Centro", "Cidade"));
        var resultado = service.calcular(destinos, matrizComAtalho(), 100);
        assertThat(resultado.sequencia()).containsExactly(1, 3, 2);
        assertThat(resultado.duracaoSegundos()).isEqualTo(21);
        assertThat(resultado.duracaoOriginalSegundos()).isEqualTo(3);
        assertThat(destinos).hasSize(3);
    }

    @Test
    void deveReconhecerRuaComDiferencasTextuaisNaMesmaCidadeMesmoEntreBairros() {
        var destinos = List.of(destino(1, " Rua São João ", "Centro", "Cidade"),
                destino(2, "rua y", "Centro", "Cidade"), destino(3, "RUA SAO  JOAO", "Outro bairro", "CIDADE"));
        assertThat(service.calcular(destinos, matrizComAtalho(), 100).sequencia()).containsExactly(1, 3, 2);
    }

    @Test
    void naoDeveTratarRuasHomonimasEmCidadesDiferentesComoUmaRua() {
        var destinos = List.of(destino(1, "rua x", "Centro", "Cidade A"),
                destino(2, "rua y", "Centro", "Cidade A"), destino(3, "rua x", "Centro", "Cidade B"));
        assertThat(service.calcular(destinos, matrizComAtalho(), 100).sequencia()).containsExactly(1, 2, 3);
    }

    @Test
    void deveUsarBairroQuandoCidadeAusenteESemIdentificacaoManterDestinosIndependentes() {
        var mesmaRua = List.of(destino(1, "rua x", "Centro", null),
                destino(2, "rua y", "Centro", null), destino(3, "rua x", "Centro", null));
        assertThat(service.calcular(mesmaRua, matrizComAtalho(), 100).sequencia()).containsExactly(1, 3, 2);
        var outroBairro = List.of(mesmaRua.get(0), mesmaRua.get(1), destino(3, "rua x", "Outro bairro", null));
        assertThat(service.calcular(outroBairro, matrizComAtalho(), 100).sequencia()).containsExactly(1, 2, 3);
        var semLocalidade = List.of(destino(1, "rua x", null, null),
                destino(2, "rua y", null, null), destino(3, "rua x", null, null));
        assertThat(service.calcular(semLocalidade, matrizComAtalho(), 100).sequencia()).containsExactly(1, 2, 3);
        var semRua = List.of(destino(1, null, "Centro", "Cidade"),
                destino(2, "rua y", "Centro", "Cidade"), destino(3, " ", "Centro", "Cidade"));
        assertThat(service.calcular(semRua, matrizComAtalho(), 100).sequencia()).containsExactly(1, 2, 3);
    }

    @Test
    void deveManterBlocosDeRuasECustosDirecionaisAposReversoesERealocacoes() {
        Random random = new Random(81732);
        for (int amostra = 0; amostra < 60; amostra++) {
            int quantidade = 3 + random.nextInt(7);
            var destinos = new ArrayList<DestinoOtimizacaoSnapshot>();
            double[][] tempos = new double[quantidade + 1][quantidade + 1];
            for (int i = 0; i <= quantidade; i++) {
                if (i > 0) destinos.add(destino(i, "rua " + (i % 3), "Centro", "Cidade"));
                for (int j = 0; j <= quantidade; j++) tempos[i][j] = i == j ? 0 : 1 + random.nextInt(500);
            }
            var matriz = new MatrizDeslocamento(tempos, tempos);
            var resultado = service.calcular(destinos, matriz, 100);
            var sequencia = resultado.sequencia();
            assertThat(sequencia).hasSize(quantidade).doesNotHaveDuplicates().doesNotContain(0);
            assertThat(semRetornos(sequencia, destinos)).isTrue();
            assertThat(resultado.duracaoSegundos()).isCloseTo(custo(sequencia, matriz), within(0.000001));
            if (resultado.limiteIteracoesAtingido()) continue;
            for (int i = 0; i < quantidade; i++) {
                for (int j = i; j < quantidade; j++) {
                    var reversao = new ArrayList<>(sequencia);
                    java.util.Collections.reverse(reversao.subList(i, j + 1));
                    if (semRetornos(reversao, destinos)) assertThat(custo(reversao, matriz)).isGreaterThanOrEqualTo(resultado.duracaoSegundos() - 0.000001);
                    if ((i > 0 && rua(sequencia.get(i - 1), destinos).equals(rua(sequencia.get(i), destinos)))
                            || (j + 1 < quantidade && rua(sequencia.get(j), destinos).equals(rua(sequencia.get(j + 1), destinos)))) continue;
                    for (int posicao = 0; posicao <= quantidade; posicao++) {
                        if (posicao >= i && posicao <= j + 1) continue;
                        var alternativa = new ArrayList<>(sequencia);
                        var bloco = new ArrayList<>(alternativa.subList(i, j + 1));
                        alternativa.subList(i, j + 1).clear();
                        alternativa.addAll(posicao > j ? posicao - bloco.size() : posicao, bloco);
                        if (semRetornos(alternativa, destinos)) assertThat(custo(alternativa, matriz)).isGreaterThanOrEqualTo(resultado.duracaoSegundos() - 0.000001);
                    }
                }
            }
        }
    }

    private DestinoOtimizacaoSnapshot destino(int indice, String rua, String bairro, String cidade) {
        return new DestinoOtimizacaoSnapshot(new UUID(0, indice), 0, rua, Integer.toString(indice), indice,
                new CoordenadaGeografica(-8.235, -34.982), bairro, cidade, "PE");
    }

    private MatrizDeslocamento matrizComAtalho() {
        double[][] tempos = {{0, 1, 100, 100}, {100, 0, 1, 10}, {100, 100, 0, 1}, {100, 100, 10, 0}};
        return new MatrizDeslocamento(tempos, tempos);
    }

    private String rua(int indice, List<DestinoOtimizacaoSnapshot> destinos) {
        return destinos.get(indice - 1).logradouro();
    }

    private boolean semRetornos(List<Integer> sequencia, List<DestinoOtimizacaoSnapshot> destinos) {
        var visitadas = new java.util.HashSet<String>();
        String anterior = null;
        for (int indice : sequencia) {
            String atual = rua(indice, destinos);
            if (!atual.equals(anterior) && !visitadas.add(atual)) return false;
            anterior = atual;
        }
        return true;
    }

    @Test
    void deveMelhorarNearestNeighborComDoisOptSemRetornarAOrigem() {
        double[][] tempos = {{0, 1, 2, 3}, {90, 0, 1, 2}, {90, 50, 0, 100}, {90, 50, 1, 0}};
        var resultado = service.calcular(destinos(3, true), new MatrizDeslocamento(tempos, tempos), 100);

        assertThat(resultado.sequencia()).containsExactly(1, 3, 2);
        assertThat(resultado.duracaoSegundos()).isEqualTo(4);
        assertThat(resultado.duracaoOriginalSegundos()).isEqualTo(102);
        assertThat(resultado.limiteIteracoesAtingido()).isFalse();
    }

    @Test
    void devePriorizarTempoMesmoQuandoDistanciaENumeracaoSugeremOutraOrdem() {
        double[][] tempos = {{0, 2, 1}, {100, 0, 100}, {100, 1, 0}};
        double[][] distancias = {{0, 1, 1000}, {1, 0, 1}, {1000, 1000, 0}};
        var resultado = service.calcular(destinos(2, true), new MatrizDeslocamento(tempos, distancias), 100);

        assertThat(resultado.sequencia()).containsExactly(2, 1);
        assertThat(resultado.duracaoSegundos()).isEqualTo(2);
        assertThat(resultado.distanciaMetros()).isEqualTo(2000);
    }

    @Test
    void deveManterAOrigemFixaParaUmaUnicaParada() {
        double[][] tempos = {{0, 12}, {100, 0}};
        var resultado = service.calcular(destinos(1, true), new MatrizDeslocamento(tempos, tempos), 100);

        assertThat(resultado.sequencia()).containsExactly(1);
        assertThat(resultado.duracaoSegundos()).isEqualTo(12);
    }

    @Test
    void deveSinalizarLimiteDeIteracoesSemPrometerOtimoGlobal() {
        double[][] tempos = {{0, 1, 2, 3}, {90, 0, 1, 2}, {90, 50, 0, 100}, {90, 50, 1, 0}};
        assertThat(service.calcular(destinos(3, true), new MatrizDeslocamento(tempos, tempos), 1)
                .limiteIteracoesAtingido()).isTrue();
    }

    @Test
    void naoDeveInventarComparacaoQuandoFaltarSequenciaOriginal() {
        double[][] tempos = {{0, 1, 2}, {1, 0, 1}, {2, 1, 0}};
        var resultado = service.calcular(destinos(2, false), new MatrizDeslocamento(tempos, tempos), 100);

        assertThat(resultado.duracaoOriginalSegundos()).isNull();
        assertThat(resultado.distanciaOriginalMetros()).isNull();
    }

    @Test
    void naoDeveInventarComparacaoQuandoOrdensOriginaisForemIguais() {
        var destinos = new ArrayList<>(destinos(2, true));
        var segundo = destinos.get(1);
        destinos.set(1, new DestinoOtimizacaoSnapshot(segundo.id(), 0, segundo.logradouro(), segundo.numero(), 1, segundo.coordenada(), "Centro", "Cidade", "UF"));
        double[][] tempos = {{0, 1, 2}, {1, 0, 1}, {2, 1, 0}};

        assertThat(service.calcular(destinos, new MatrizDeslocamento(tempos, tempos), 100).duracaoOriginalSegundos()).isNull();
    }

    @Test
    void devePreferirContinuidadeDaRuaEmEmpateDeTempoSemUnirParadas() {
        var destinos = List.of(
                new DestinoOtimizacaoSnapshot(new UUID(0, 1), 0, "rua x", "1", null, new CoordenadaGeografica(0, 1), "Centro", "Cidade", "UF"),
                new DestinoOtimizacaoSnapshot(new UUID(0, 2), 0, "rua y", "2", null, new CoordenadaGeografica(0, 2), "Centro", "Cidade", "UF"),
                new DestinoOtimizacaoSnapshot(new UUID(0, 3), 0, "rua x", "127", null, new CoordenadaGeografica(0, 3), "Centro", "Cidade", "UF"));
        double[][] tempos = {{0, 1, 5, 5}, {10, 0, 10, 10}, {10, 10, 0, 10}, {10, 10, 10, 0}};

        assertThat(service.calcular(destinos, new MatrizDeslocamento(tempos, tempos), 100).sequencia()).containsExactly(1, 3, 2);
    }

    @Test
    void deveUsarNumeroComoDesempateSemSubstituirTempoPelasVias() {
        var ponto = new CoordenadaGeografica(-23.55, -46.63);
        var destinos = List.of(
                new DestinoOtimizacaoSnapshot(new UUID(0, 1), 0, "rua x", "1", null, ponto, "Centro", "Cidade", "UF"),
                new DestinoOtimizacaoSnapshot(new UUID(0, 2), 0, "rua x", "128", null, ponto, "Centro", "Cidade", "UF"),
                new DestinoOtimizacaoSnapshot(new UUID(0, 3), 0, "rua x", "2", null, ponto, "Centro", "Cidade", "UF"));
        double[][] tempos = {{0, 1, 5, 5}, {10, 0, 10, 10}, {10, 10, 0, 10}, {10, 10, 10, 0}};

        assertThat(service.calcular(destinos, new MatrizDeslocamento(tempos, tempos), 100).sequencia()).containsExactly(1, 3, 2);
    }

    @Test
    void deveRespeitarCustosDirecionaisEPreservarTodosOsDestinosEmMatrizesVariadas() {
        Random random = new Random(62419);
        for (int amostra = 0; amostra < 100; amostra++) {
            int quantidade = 2 + random.nextInt(7);
            double[][] tempos = new double[quantidade + 1][quantidade + 1];
            for (int i = 0; i <= quantidade; i++) {
                for (int j = 0; j <= quantidade; j++) {
                    tempos[i][j] = i == j ? 0 : 1 + random.nextInt(500);
                }
            }
            var matriz = new MatrizDeslocamento(tempos, tempos);
            var resultado = service.calcular(destinos(quantidade, true), matriz, 100);
            assertThat(resultado.sequencia()).hasSize(quantidade).doesNotHaveDuplicates().doesNotContain(0);
            double total = custo(resultado.sequencia(), matriz);
            assertThat(resultado.duracaoSegundos()).isCloseTo(total, within(0.000001));
            assertThat(total).isLessThanOrEqualTo(resultado.duracaoOriginalSegundos());
            var semReferencia = service.calcular(destinos(quantidade, false), matriz, 100);
            double totalSemReferencia = custo(semReferencia.sequencia(), matriz);
            // Verifica por soma completa, independente do cálculo incremental de reversão do algoritmo.
            for (int i = 0; i < quantidade - 1; i++) {
                for (int j = i + 1; j < quantidade; j++) {
                    var alternativa = new ArrayList<>(semReferencia.sequencia());
                    java.util.Collections.reverse(alternativa.subList(i, j + 1));
                    if (!semReferencia.limiteIteracoesAtingido()) {
                        assertThat(custo(alternativa, matriz)).isGreaterThanOrEqualTo(totalSemReferencia - 0.000001);
                    }
                }
            }
        }
    }

    @Test
    void deveRecusarMatrizIncompativelComOsDestinos() {
        double[][] tempos = {{0, 1}, {1, 0}};
        assertThatThrownBy(() -> service.calcular(destinos(2, false), new MatrizDeslocamento(tempos, tempos), 100))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private List<DestinoOtimizacaoSnapshot> destinos(int quantidade, boolean ordemOriginal) {
        List<DestinoOtimizacaoSnapshot> destinos = new ArrayList<>();
        for (int indice = 1; indice <= quantidade; indice++) {
            destinos.add(new DestinoOtimizacaoSnapshot(new UUID(0, indice), 0, "rua x", Integer.toString(indice),
                    ordemOriginal ? indice : null, new CoordenadaGeografica(-23.55, -46.63), "Centro", "Cidade", "UF"));
        }
        return destinos;
    }

    private double custo(List<Integer> sequencia, MatrizDeslocamento matriz) {
        int anterior = 0;
        double custo = 0;
        for (int atual : sequencia) {
            custo += matriz.tempo(anterior, atual);
            anterior = atual;
        }
        return custo;
    }
}
