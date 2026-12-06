package com.trecholog.trecholog_core.util;

import com.trecholog.trecholog_core.model.CoordenadaGeografica;

import java.util.Optional;

public final class CoordenadasUtil {

    private CoordenadasUtil() {
    }

    public static Optional<CoordenadaGeografica> interpretar(String latitude, String longitude) {
        if (latitude == null || longitude == null) {
            return Optional.empty();
        }
        try {
            return CoordenadaGeografica.de(Double.valueOf(latitude.strip().replace(',', '.')),
                    Double.valueOf(longitude.strip().replace(',', '.')));
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }
}
