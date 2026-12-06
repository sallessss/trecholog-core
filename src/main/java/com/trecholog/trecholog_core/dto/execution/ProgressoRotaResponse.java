package com.trecholog.trecholog_core.dto.execution;

import com.trecholog.trecholog_core.enums.StatusRota;
import java.time.Instant;
import java.util.UUID;

public record ProgressoRotaResponse(UUID rotaId, StatusRota status, int quantidadeParadas,
                                    long paradasPendentes, long paradasConcluidas, long paradasNaoRealizadas,
                                    double percentualResolvido, int quantidadeEncomendas,
                                    long encomendasPendentes, long encomendasConcluidas, long encomendasNaoRealizadas,
                                    UUID proximaParadaId, Instant dataInicio, Instant dataConclusao) {
}
