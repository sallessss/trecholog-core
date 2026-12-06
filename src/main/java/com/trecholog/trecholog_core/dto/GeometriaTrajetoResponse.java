package com.trecholog.trecholog_core.dto;

import java.util.List;

public record GeometriaTrajetoResponse(String type, List<List<List<Double>>> coordinates) {
}
