package com.trecholog.trecholog_core.mapper;

import com.trecholog.trecholog_core.dto.destination.DestinoFisicoResponse;
import com.trecholog.trecholog_core.dto.destination.EncomendaDestinoResponse;
import com.trecholog.trecholog_core.model.DestinoFisico;
import com.trecholog.trecholog_core.model.Encomenda;

import java.util.Comparator;
import java.util.List;

public final class DestinoFisicoMapper {

    private DestinoFisicoMapper() {
    }

    public static DestinoFisicoResponse paraResponse(DestinoFisico destino, List<Encomenda> encomendas) {
        List<EncomendaDestinoResponse> originais = encomendas.stream()
                .sorted(Comparator.comparing(Encomenda::getCodigoRastreamento))
                .map(encomenda -> new EncomendaDestinoResponse(encomenda.getId(), encomenda.getCodigoRastreamento(),
                        encomenda.getSequenceOriginal(), encomenda.getStopOriginal(), encomenda.getEnderecoOriginal(),
                        encomenda.getBairroOriginal(), encomenda.getCidadeOriginal(), encomenda.getEstadoOriginal(),
                        encomenda.getCepOriginal(), encomenda.getLatitudeOriginal(), encomenda.getLongitudeOriginal())).toList();

        return new DestinoFisicoResponse(destino.getId(), destino.getEnderecoNormalizado(), destino.getLogradouro(),
                destino.getNumero(), destino.getComplemento(), destino.getBairro(), destino.getCidade(), destino.getEstado(),
                destino.getCep(), destino.getLatitude(), destino.getLongitude(), destino.getOrdemOriginal(),
                destino.getStatus(), destino.isNecessitaRevisao(), destino.getMotivoRevisao(), originais.size(), originais,
                GeocodificacaoMapper.paraResponse(destino));
    }
}
