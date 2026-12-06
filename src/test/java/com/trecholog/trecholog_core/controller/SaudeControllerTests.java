package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.config.SegurancaConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SaudeController.class)
@Import(SegurancaConfig.class)
class SaudeControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void deveConsultarSaudeSemAutenticacao() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"status\":\"UP\"}"));
    }

    @Test
    void deveBloquearOutrosCaminhos() throws Exception {
        mockMvc.perform(get("/api/rotas"))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveBloquearEscritaNoEndpointDeSaude() throws Exception {
        mockMvc.perform(post("/api/health"))
                .andExpect(status().isForbidden());
    }
}
