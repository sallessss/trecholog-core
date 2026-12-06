package com.trecholog.trecholog_core.model;

public final class MatrizDeslocamento {

    private final double[][] tempos;
    private final double[][] distancias;

    public MatrizDeslocamento(double[][] tempos, double[][] distancias) {
        if (tempos == null || distancias == null || tempos.length < 2 || tempos.length != distancias.length) {
            throw new IllegalArgumentException("A matriz deve incluir a origem e ao menos um destino.");
        }
        this.tempos = copiar(tempos);
        this.distancias = copiar(distancias);
    }

    private double[][] copiar(double[][] valores) {
        double[][] copia = new double[valores.length][valores.length];
        for (int linha = 0; linha < valores.length; linha++) {
            if (valores[linha] == null || valores[linha].length != valores.length) {
                throw new IllegalArgumentException("A matriz deve ser quadrada e completa.");
            }
            for (int coluna = 0; coluna < valores.length; coluna++) {
                double valor = valores[linha][coluna];
                if (!Double.isFinite(valor) || valor < 0 || (linha == coluna && valor != 0)) {
                    throw new IllegalArgumentException("A matriz deve conter custos finitos, não negativos e diagonal zero.");
                }
                copia[linha][coluna] = valor;
            }
        }
        return copia;
    }

    public int tamanho() {
        return tempos.length;
    }

    public double tempo(int origem, int destino) {
        return tempos[origem][destino];
    }

    public double distancia(int origem, int destino) {
        return distancias[origem][destino];
    }
}
