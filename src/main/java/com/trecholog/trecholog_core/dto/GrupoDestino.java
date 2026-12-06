package com.trecholog.trecholog_core.dto;

import com.trecholog.trecholog_core.model.Encomenda;

import java.util.List;

public record GrupoDestino(EnderecoNormalizado endereco, Double latitude, Double longitude,
                           List<Encomenda> encomendas, boolean necessitaRevisao, String motivoRevisao) {
}
