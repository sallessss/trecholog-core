package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.optimization.DestinoOtimizacaoSnapshot;
import com.trecholog.trecholog_core.dto.optimization.ResultadoOtimizacao;
import com.trecholog.trecholog_core.model.MatrizDeslocamento;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.UUID;
import java.text.Normalizer;
import java.util.stream.IntStream;

@Service
public class AlgoritmoOtimizacaoService {

    private static final double TOLERANCIA = 0.0000001;

    public ResultadoOtimizacao calcular(List<DestinoOtimizacaoSnapshot> destinos, MatrizDeslocamento matriz, int maxIteracoes) {
        if (destinos.isEmpty() || matriz.tamanho() != destinos.size() + 1 || maxIteracoes < 1) {
            throw new IllegalArgumentException("Os destinos e a matriz devem corresponder e o limite deve ser positivo.");
        }

        var ruas = new ArrayList<Rua>();
        ruas.add(null);
        destinos.forEach(destino -> ruas.add(identificarRua(destino)));
        List<Integer> sequencia = nearestNeighbor(destinos, matriz, ruas);
        Double duracaoOriginal = null;
        Double distanciaOriginal = null;

        if (ordemOriginalDisponivel(destinos)) {
            List<Integer> original = IntStream.rangeClosed(1, destinos.size()).boxed()
                    .sorted(Comparator.comparing(indice -> destinos.get(indice - 1).ordemOriginal())).toList();
            duracaoOriginal = custo(original, matriz, false);
            distanciaOriginal = custo(original, matriz, true);
            var porRua = new LinkedHashMap<Rua, List<Integer>>();
            original.forEach(indice -> porRua.computeIfAbsent(ruas.get(indice), chave -> new ArrayList<>()).add(indice));
            var originalPorRua = porRua.values().stream().flatMap(List::stream).toList();
            if (custo(originalPorRua, matriz, false) < custo(sequencia, matriz, false)) {
                sequencia = new ArrayList<>(originalPorRua);
            }
        }
        boolean limiteAtingido = melhorar(sequencia, matriz, ruas, maxIteracoes);
        return new ResultadoOtimizacao(List.copyOf(sequencia), custo(sequencia, matriz, false),
                custo(sequencia, matriz, true), duracaoOriginal, distanciaOriginal, limiteAtingido);
    }

    private List<Integer> nearestNeighbor(List<DestinoOtimizacaoSnapshot> destinos, MatrizDeslocamento matriz, List<Rua> ruas) {
        List<Integer> restantes = new ArrayList<>(IntStream.rangeClosed(1, destinos.size()).boxed().toList());
        List<Integer> sequencia = new ArrayList<>();
        int atual = 0;

        while (!restantes.isEmpty()) {
            int origem = atual;
            var anterior = origem == 0 ? null : destinos.get(origem - 1);
            Comparator<Integer> criterio = Comparator.comparingInt((Integer indice) -> mesmaRua(origem, indice, ruas) ? 0 : 1)
                    .thenComparingDouble(indice -> matriz.tempo(origem, indice))
                    .thenComparingDouble(indice -> matriz.distancia(origem, indice))
                    .thenComparingDouble(indice -> diferencaNumero(anterior, destinos.get(indice - 1)))
                    .thenComparingDouble(indice -> anterior == null ? 0
                            : anterior.coordenada().distanciaMetros(destinos.get(indice - 1).coordenada()))
                    .thenComparing(indice -> destinos.get(indice - 1).ordemOriginal(), Comparator.nullsLast(Integer::compareTo))
                    .thenComparing(indice -> destinos.get(indice - 1).id());
            atual = Collections.min(restantes, criterio);
            sequencia.add(atual);
            restantes.remove(Integer.valueOf(atual));
        }

        return sequencia;
    }

    private boolean melhorar(List<Integer> sequencia, MatrizDeslocamento matriz, List<Rua> ruas, int maxIteracoes) {
        for (int iteracao = 0; iteracao < maxIteracoes; iteracao++) {
            double[] reversos = custosReversos(sequencia, matriz);
            double melhorDiferenca = -TOLERANCIA;
            Movimento melhor = null;
            for (int primeiro = 0; primeiro < sequencia.size() - 1; primeiro++) {
                for (int ultimo = primeiro + 1; ultimo < sequencia.size(); ultimo++) {
                    boolean mesmaRua = mesmaRua(sequencia.get(primeiro), sequencia.get(ultimo), ruas);
                    if (!mesmaRua && !(limiteDeRua(sequencia, primeiro, ruas) && limiteDeRua(sequencia, ultimo + 1, ruas))) {
                        continue;
                    }
                    double diferenca = diferencaReversao(sequencia, matriz, reversos, primeiro, ultimo);
                    if (diferenca < melhorDiferenca) {
                        melhorDiferenca = diferenca;
                        melhor = new Movimento(primeiro, ultimo, -1);
                    }
                }
            }
            for (int inicio = 0; inicio < sequencia.size();) {
                int fim = inicio;
                while (fim + 1 < sequencia.size() && mesmaRua(sequencia.get(inicio), sequencia.get(fim + 1), ruas)) {
                    fim++;
                }
                for (int insercao = 0; insercao <= sequencia.size(); insercao++) {
                    if ((insercao >= inicio && insercao <= fim + 1) || !limiteDeRua(sequencia, insercao, ruas)) {
                        continue;
                    }
                    double diferenca = diferencaRealocacao(sequencia, matriz, inicio, fim, insercao);
                    if (diferenca < melhorDiferenca) {
                        melhorDiferenca = diferenca;
                        melhor = new Movimento(inicio, fim, insercao);
                    }
                }
                inicio = fim + 1;
            }
            if (melhor == null) {
                return false;
            }
            aplicar(sequencia, melhor);
        }

        return true;
    }

    private boolean limiteDeRua(List<Integer> sequencia, int posicao, List<Rua> ruas) {
        return posicao == 0 || posicao == sequencia.size()
                || !mesmaRua(sequencia.get(posicao - 1), sequencia.get(posicao), ruas);
    }

    private double diferencaRealocacao(List<Integer> sequencia, MatrizDeslocamento matriz, int inicio, int fim, int insercao) {
        int anterior = inicio == 0 ? 0 : sequencia.get(inicio - 1);
        int primeiro = sequencia.get(inicio);
        int ultimo = sequencia.get(fim);
        int encaixe = insercao == 0 ? 0 : sequencia.get(insercao - 1);
        double diferenca = -matriz.tempo(anterior, primeiro) + matriz.tempo(encaixe, primeiro);
        if (fim + 1 < sequencia.size()) {
            int proximo = sequencia.get(fim + 1);
            diferenca += matriz.tempo(anterior, proximo) - matriz.tempo(ultimo, proximo);
        }
        if (insercao < sequencia.size()) {
            int proximo = sequencia.get(insercao);
            diferenca += matriz.tempo(ultimo, proximo) - matriz.tempo(encaixe, proximo);
        }
        return diferenca;
    }

    private void aplicar(List<Integer> sequencia, Movimento movimento) {
        if (movimento.insercao() == -1) {
            Collections.reverse(sequencia.subList(movimento.inicio(), movimento.fim() + 1));
            return;
        }
        var bloco = new ArrayList<>(sequencia.subList(movimento.inicio(), movimento.fim() + 1));
        sequencia.subList(movimento.inicio(), movimento.fim() + 1).clear();
        int insercao = movimento.insercao() > movimento.fim() ? movimento.insercao() - bloco.size() : movimento.insercao();
        sequencia.addAll(insercao, bloco);
    }

    private boolean mesmaRua(int primeiro, int segundo, List<Rua> ruas) {
        return primeiro != 0 && segundo != 0 && ruas.get(primeiro).equals(ruas.get(segundo));
    }

    private Rua identificarRua(DestinoOtimizacaoSnapshot destino) {
        String logradouro = normalizar(destino.logradouro());
        String cidade = normalizar(destino.cidade());
        String bairro = cidade.isEmpty() ? normalizar(destino.bairro()) : "";
        UUID isolado = logradouro.isEmpty() || (cidade.isEmpty() && bairro.isEmpty()) ? destino.id() : null;
        return new Rua(logradouro, cidade, normalizar(destino.estado()), bairro, isolado);
    }

    private String normalizar(String valor) {
        return valor == null ? "" : Normalizer.normalize(valor, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).strip().replaceAll("\\s+", " ");
    }

    private record Rua(String logradouro, String cidade, String estado, String bairroSemCidade, UUID destinoIsolado) {
    }

    private record Movimento(int inicio, int fim, int insercao) {
    }

    private double[] custosReversos(List<Integer> sequencia, MatrizDeslocamento matriz) {
        double[] acumulados = new double[sequencia.size()];
        for (int indice = 1; indice < sequencia.size(); indice++) {
            int anterior = sequencia.get(indice - 1);
            int atual = sequencia.get(indice);
            acumulados[indice] = acumulados[indice - 1] + matriz.tempo(atual, anterior) - matriz.tempo(anterior, atual);
        }

        return acumulados;
    }

    private double diferencaReversao(List<Integer> sequencia, MatrizDeslocamento matriz,
                                     double[] reversos, int inicio, int fim) {
        int anterior = inicio == 0 ? 0 : sequencia.get(inicio - 1);
        int primeiro = sequencia.get(inicio);
        int ultimo = sequencia.get(fim);
        double diferenca = matriz.tempo(anterior, ultimo) - matriz.tempo(anterior, primeiro)
                + reversos[fim] - reversos[inicio];
        if (fim + 1 < sequencia.size()) {
            int proximo = sequencia.get(fim + 1);
            diferenca += matriz.tempo(primeiro, proximo) - matriz.tempo(ultimo, proximo);
        }

        return diferenca;
    }

    private double custo(List<Integer> sequencia, MatrizDeslocamento matriz, boolean distancia) {
        int anterior = 0;
        double total = 0;
        for (int atual : sequencia) {
            total += distancia ? matriz.distancia(anterior, atual) : matriz.tempo(anterior, atual);
            anterior = atual;
        }
        if (!Double.isFinite(total)) {
            throw new IllegalArgumentException("A matriz contém custos que excedem os limites de cálculo.");
        }

        return total;
    }

    private boolean ordemOriginalDisponivel(List<DestinoOtimizacaoSnapshot> destinos) {
        var ordens = new HashSet<Integer>();
        return destinos.stream().allMatch(destino -> destino.ordemOriginal() != null
                && destino.ordemOriginal() > 0 && ordens.add(destino.ordemOriginal()));
    }

    private boolean mesmaRua(DestinoOtimizacaoSnapshot anterior, DestinoOtimizacaoSnapshot atual) {
        return anterior != null && anterior.logradouro() != null && !anterior.logradouro().isBlank()
                && anterior.logradouro().equals(atual.logradouro());
    }

    private double diferencaNumero(DestinoOtimizacaoSnapshot anterior, DestinoOtimizacaoSnapshot atual) {
        if (!mesmaRua(anterior, atual)) {
            return Double.POSITIVE_INFINITY;
        }

        try {
            return Math.abs((double) Long.parseLong(anterior.numero()) - Long.parseLong(atual.numero()));
        } catch (NumberFormatException exception) {
            return Double.POSITIVE_INFINITY;
        }
    }
}
