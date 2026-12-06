package com.trecholog.trecholog_core.dto.optimization;

import java.util.List;

public record ResultadoOtimizacao(List<Integer> sequencia, double duracaoSegundos, double distanciaMetros,
                                  Double duracaoOriginalSegundos, Double distanciaOriginalMetros,
                                  boolean limiteIteracoesAtingido) {
}
