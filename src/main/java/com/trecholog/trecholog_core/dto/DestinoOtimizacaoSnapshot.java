package com.trecholog.trecholog_core.dto;

import com.trecholog.trecholog_core.model.CoordenadaGeografica;

import java.util.UUID;

public record DestinoOtimizacaoSnapshot(UUID id, long versao, String logradouro, String numero,
                                       Integer ordemOriginal, CoordenadaGeografica coordenada) {
}
