package com.trecholog.trecholog_core.model;

import java.util.Optional;

public record CoordenadaGeografica(double latitude, double longitude) {

    public boolean valida() {
        return Double.isFinite(latitude) && Double.isFinite(longitude)
                && Math.abs(latitude) <= 90 && Math.abs(longitude) <= 180;
    }

    public static Optional<CoordenadaGeografica> de(Double latitude, Double longitude) {
        if (latitude == null || longitude == null) {
            return Optional.empty();
        }
        CoordenadaGeografica coordenada = new CoordenadaGeografica(latitude, longitude);
        return coordenada.valida() ? Optional.of(coordenada) : Optional.empty();
    }

    public double distanciaMetros(CoordenadaGeografica outra) {
        double senoLatitude = Math.sin(Math.toRadians(outra.latitude - latitude) / 2);
        double senoLongitude = Math.sin(Math.toRadians(outra.longitude - longitude) / 2);
        double valor = senoLatitude * senoLatitude + Math.cos(Math.toRadians(latitude))
                * Math.cos(Math.toRadians(outra.latitude)) * senoLongitude * senoLongitude;
        return 2 * 6_371_000 * Math.asin(Math.sqrt(Math.min(1, valor)));
    }
}
