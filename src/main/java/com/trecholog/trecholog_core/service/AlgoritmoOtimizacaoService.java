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
import java.util.stream.IntStream;

@Service
public class AlgoritmoOtimizacaoService {

    private static final double TOLERANCIA = 0.0000001;

    public ResultadoOtimizacao calcular(List<DestinoOtimizacaoSnapshot> destinos, MatrizDeslocamento matriz, int maxIteracoes) {
        if (destinos.isEmpty() || matriz.tamanho() != destinos.size() + 1 || maxIteracoes < 1) {
            throw new IllegalArgumentException("Os destinos e a matriz devem corresponder e o limite deve ser positivo.");
        }

        List<Integer> sequencia = nearestNeighbor(destinos, matriz);
        boolean limiteAtingido = melhorarComDoisOpt(sequencia, matriz, maxIteracoes);
        Double duracaoOriginal = null;
        Double distanciaOriginal = null;

        if (ordemOriginalDisponivel(destinos)) {
            List<Integer> original = IntStream.rangeClosed(1, destinos.size()).boxed()
                    .sorted(Comparator.comparing(indice -> destinos.get(indice - 1).ordemOriginal())).toList();
            duracaoOriginal = custo(original, matriz, false);
            distanciaOriginal = custo(original, matriz, true);
            if (duracaoOriginal < custo(sequencia, matriz, false)) {
                sequencia = new ArrayList<>(original);
            }
        }
        return new ResultadoOtimizacao(List.copyOf(sequencia), custo(sequencia, matriz, false),
                custo(sequencia, matriz, true), duracaoOriginal, distanciaOriginal, limiteAtingido);
    }

    private List<Integer> nearestNeighbor(List<DestinoOtimizacaoSnapshot> destinos, MatrizDeslocamento matriz) {
        List<Integer> restantes = new ArrayList<>(IntStream.rangeClosed(1, destinos.size()).boxed().toList());
        List<Integer> sequencia = new ArrayList<>();
        int atual = 0;

        while (!restantes.isEmpty()) {
            int origem = atual;
            var anterior = origem == 0 ? null : destinos.get(origem - 1);
            Comparator<Integer> criterio = Comparator.comparingDouble((Integer indice) -> matriz.tempo(origem, indice))
                    .thenComparingInt(indice -> mesmaRua(anterior, destinos.get(indice - 1)) ? 0 : 1)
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

    private boolean melhorarComDoisOpt(List<Integer> sequencia, MatrizDeslocamento matriz, int maxIteracoes) {
        for (int iteracao = 0; iteracao < maxIteracoes; iteracao++) {
            double[] reversos = custosReversos(sequencia, matriz);
            double melhorDiferenca = -TOLERANCIA;
            int inicio = -1;
            int fim = -1;
            for (int primeiro = 0; primeiro < sequencia.size() - 1; primeiro++) {
                for (int ultimo = primeiro + 1; ultimo < sequencia.size(); ultimo++) {
                    double diferenca = diferencaReversao(sequencia, matriz, reversos, primeiro, ultimo);
                    if (diferenca < melhorDiferenca) {
                        melhorDiferenca = diferenca;
                        inicio = primeiro;
                        fim = ultimo;
                    }
                }
            }
            if (inicio == -1) {
                return false;
            }
            // A soma inclui os arcos internos invertidos, pois os custos do OSRM são direcionais.
            Collections.reverse(sequencia.subList(inicio, fim + 1));
        }

        return true;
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
