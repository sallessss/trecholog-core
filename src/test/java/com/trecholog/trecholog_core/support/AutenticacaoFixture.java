package com.trecholog.trecholog_core.support;

import com.trecholog.trecholog_core.security.UsuarioAutenticado;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import java.time.Instant;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

public final class AutenticacaoFixture {

    private AutenticacaoFixture() {
    }

    public static RequestPostProcessor como(UUID id) {
        return request -> {
            request.setAttribute("usuarioTeste", id);
            return user(new UsuarioAutenticado(id, "Teste", id + "@example.com", Instant.EPOCH, null)).postProcessRequest(request);
        };
    }

    public static MockMvc mockMvcAutenticado(WebApplicationContext context, UUID id) {
        return MockMvcBuilders.webAppContextSetup(context).apply(springSecurity())
                .defaultRequest(get("/").with(request -> {
                    UUID escolhido = (UUID) request.getAttribute("usuarioTeste");
                    return como(escolhido == null ? id : escolhido).postProcessRequest(request);
                }).with(csrf())).build();
    }
}
