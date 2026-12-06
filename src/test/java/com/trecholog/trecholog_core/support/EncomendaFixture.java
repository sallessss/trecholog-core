package com.trecholog.trecholog_core.support;

import com.trecholog.trecholog_core.model.Encomenda;

public final class EncomendaFixture {

    private EncomendaFixture() {
    }

    public static Encomenda nova(String codigo, String endereco) {
        Encomenda encomenda = new Encomenda();
        encomenda.setCodigoRastreamento(codigo);
        encomenda.setIdentificadorOriginal("AT-FASE4");
        encomenda.setEnderecoOriginal(endereco);
        encomenda.setBairroOriginal("Centro");
        encomenda.setCidadeOriginal("São Paulo");
        encomenda.setEstadoOriginal("SP");
        encomenda.setCepOriginal("01001-000");
        encomenda.setSequenceOriginal("1");
        encomenda.setStopOriginal("1");
        return encomenda;
    }
}
