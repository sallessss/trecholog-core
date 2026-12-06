package com.trecholog.trecholog_core.mapper;

import com.trecholog.trecholog_core.dto.route.EncomendaResponse;
import com.trecholog.trecholog_core.dto.route.RotaDetalheResponse;
import com.trecholog.trecholog_core.dto.route.RotaResumoResponse;
import com.trecholog.trecholog_core.model.Encomenda;
import com.trecholog.trecholog_core.model.Rota;
import java.util.Comparator;
import java.util.List;

public final class RotaMapper {

    private RotaMapper() {
    }

    public static RotaResumoResponse resumo(Rota rota) {
        return new RotaResumoResponse(rota.getId(), rota.getNome(), rota.getIdentificadorOriginal(), rota.getStatus(),
                rota.getDataCriacao(), rota.getDataInicio(), rota.getDataConclusao(), rota.getDataOtimizacao());
    }

    public static RotaDetalheResponse detalhe(Rota rota, List<Encomenda> encomendas) {
        var registros = encomendas.stream().sorted(Comparator.comparing(Encomenda::getCodigoRastreamento))
                .map(encomenda -> new EncomendaResponse(encomenda.getId(), encomenda.getDestinoFisicoId(),
                        encomenda.getIdentificadorOriginal(), encomenda.getSequenceOriginal(), encomenda.getStopOriginal(),
                        encomenda.getCodigoRastreamento(), encomenda.getEnderecoOriginal(), encomenda.getBairroOriginal(),
                        encomenda.getCidadeOriginal(), encomenda.getEstadoOriginal(), encomenda.getCepOriginal(),
                        encomenda.getLatitudeOriginal(), encomenda.getLongitudeOriginal(), encomenda.getDataImportacao())).toList();
        return new RotaDetalheResponse(resumo(rota), rota.getLatitudeOrigem(), rota.getLongitudeOrigem(),
                rota.getDistanciaEstimada(), rota.getDuracaoEstimada(), registros);
    }
}
