package com.trecholog.trecholog_core.dto.geocoding;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record NominatimResponse(@JsonProperty("lat") String latitude,
                                @JsonProperty("lon") String longitude,
                                @JsonProperty("address") Map<String, String> endereco) {
}
