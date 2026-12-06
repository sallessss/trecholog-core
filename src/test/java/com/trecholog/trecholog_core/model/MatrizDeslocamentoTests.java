package com.trecholog.trecholog_core.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MatrizDeslocamentoTests {

    @Test
    void devePreservarAssimetriaEImpedirMutacaoExterna() {
        double[][] tempos = {{0, 10}, {50, 0}};
        var matriz = new MatrizDeslocamento(tempos, tempos);
        tempos[0][1] = 999;

        assertThat(matriz.tempo(0, 1)).isEqualTo(10);
        assertThat(matriz.tempo(1, 0)).isEqualTo(50);
        assertThat(matriz.distancia(0, 1)).isEqualTo(10);
    }

    @Test
    void deveRejeitarCustosInvalidosOuMatrizIncompleta() {
        double[][] valida = {{0, 1}, {1, 0}};
        assertThatThrownBy(() -> new MatrizDeslocamento(new double[][]{{0}}, valida)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MatrizDeslocamento(new double[][]{{0, Double.NaN}, {1, 0}}, valida))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MatrizDeslocamento(valida, new double[][]{{0, -1}, {1, 0}}))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
