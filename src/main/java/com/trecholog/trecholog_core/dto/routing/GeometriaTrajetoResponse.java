package com.trecholog.trecholog_core.dto.routing;

import java.util.List;

public record GeometriaTrajetoResponse(String type, List<List<List<Double>>> coordinates) {
}
