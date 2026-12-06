package com.trecholog.trecholog_core.dto;

import com.trecholog.trecholog_core.enums.StatusDestinoFisico;
import java.util.List;
import java.util.UUID;

public record DestinoFisicoResponse(UUID id, String enderecoNormalizado, String logradouro, String numero,
                                    String complemento, String bairro, String cidade, String estado, String cep,
                                    Double latitude, Double longitude, Integer ordemOriginal,
                                    StatusDestinoFisico status, boolean necessitaRevisao, String motivoRevisao,
                                    int quantidadeEncomendas, List<EncomendaDestinoResponse> encomendas,
                                    GeocodificacaoDestinoResponse geocodificacao) {
}
