package com.trecholog.trecholog_core.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record OsrmTableResponse(String code, Double[][] durations, Double[][] distances,
                                @JsonProperty("fallback_speed_cells") List<List<Integer>> celulasEstimadas) {
}
