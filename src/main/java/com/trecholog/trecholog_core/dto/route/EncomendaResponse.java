package com.trecholog.trecholog_core.dto.route;

import java.time.Instant;
import java.util.UUID;

public record EncomendaResponse(UUID id, UUID destinoFisicoId, String identificadorOriginal,
                                String sequenceOriginal, String stopOriginal, String codigoRastreamento,
                                String enderecoOriginal, String bairroOriginal, String cidadeOriginal,
                                String estadoOriginal, String cepOriginal, String latitudeOriginal,
                                String longitudeOriginal, Instant dataImportacao) {
}
