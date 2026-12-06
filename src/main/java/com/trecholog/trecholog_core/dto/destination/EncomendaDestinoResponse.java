package com.trecholog.trecholog_core.dto.destination;

import java.util.UUID;

public record EncomendaDestinoResponse(UUID id, String codigoRastreamento, String sequenceOriginal,
                                       String stopOriginal, String enderecoOriginal, String bairroOriginal,
                                       String cidadeOriginal, String estadoOriginal, String cepOriginal,
                                       String latitudeOriginal, String longitudeOriginal) {
}
