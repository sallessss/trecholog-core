package com.trecholog.trecholog_core.dto.routing;

import java.util.List;

public record OsrmRouteResponse(String code, List<Rota> routes) {

    public record Rota(Double distance, Double duration, Geometria geometry, List<Trecho> legs) {
    }

    public record Geometria(String type, List<List<Double>> coordinates) {
    }

    public record Trecho(Double distance, Double duration) {
    }
}
