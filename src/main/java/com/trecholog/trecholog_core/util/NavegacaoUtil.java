package com.trecholog.trecholog_core.util;

import com.trecholog.trecholog_core.model.CoordenadaGeografica;

public final class NavegacaoUtil {

    private NavegacaoUtil() {
    }

    public static String link(Double latitude, Double longitude) {
        return CoordenadaGeografica.de(latitude, longitude)
                .map(coordenada -> "https://www.google.com/maps/dir/?api=1&destination="
                        + coordenada.latitude() + "%2C" + coordenada.longitude() + "&travelmode=driving")
                .orElse(null);
    }
}
