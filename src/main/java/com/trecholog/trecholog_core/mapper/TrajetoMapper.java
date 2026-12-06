package com.trecholog.trecholog_core.mapper;

import com.trecholog.trecholog_core.dto.routing.TrajetoRotaResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class TrajetoMapper {

    private final ObjectMapper objectMapper;

    public String serializar(TrajetoRotaResponse trajeto) {
        return objectMapper.writeValueAsString(trajeto);
    }

    public TrajetoRotaResponse desserializar(String json) {
        return objectMapper.readValue(json, TrajetoRotaResponse.class);
    }
}
