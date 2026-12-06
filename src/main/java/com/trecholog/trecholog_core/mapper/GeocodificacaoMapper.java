package com.trecholog.trecholog_core.mapper;

import com.trecholog.trecholog_core.dto.geocoding.ConsultaGeocodificacao;
import com.trecholog.trecholog_core.dto.geocoding.GeocodificacaoDestinoResponse;
import com.trecholog.trecholog_core.dto.geocoding.ResultadoGeocodificacao;
import com.trecholog.trecholog_core.enums.StatusGeocodificacao;
import com.trecholog.trecholog_core.model.CoordenadaGeografica;
import com.trecholog.trecholog_core.model.DestinoFisico;

public final class GeocodificacaoMapper {

    private GeocodificacaoMapper() {
    }

    public static ConsultaGeocodificacao paraConsulta(DestinoFisico destino) {
        return new ConsultaGeocodificacao(texto(destino.getLogradouro()), texto(destino.getNumero()),
                texto(destino.getCidade()), texto(destino.getEstado()), texto(destino.getCep()), texto(destino.getBairro()));
    }

    public static ResultadoGeocodificacao paraResultado(DestinoFisico destino) {
        return new ResultadoGeocodificacao(destino.getStatusGeocodificacao(),
                CoordenadaGeografica.de(destino.getLatitude(), destino.getLongitude()).orElse(null),
                destino.getErroGeocodificacao(), destino.getDataGeocodificacao(), destino.getProvedorGeocodificacao(),
                destino.getChaveGeocodificacao());
    }

    public static GeocodificacaoDestinoResponse paraResponse(DestinoFisico destino) {
        return new GeocodificacaoDestinoResponse(destino.getId(), destino.getLatitude(), destino.getLongitude(),
                destino.getStatusGeocodificacao(), CoordenadaGeografica.de(destino.getLatitude(), destino.getLongitude()).isEmpty(),
                destino.getErroGeocodificacao(), destino.getDataGeocodificacao(), destino.getProvedorGeocodificacao(),
                destino.getStatusGeocodificacao() == StatusGeocodificacao.GEOCODIFICADO
                        ? "© OpenStreetMap contributors (ODbL) — https://www.openstreetmap.org/copyright" : null);
    }

    private static String texto(String valor) {
        return valor == null ? "" : valor.strip();
    }
}
