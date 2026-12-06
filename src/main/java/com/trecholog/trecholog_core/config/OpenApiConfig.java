package com.trecholog.trecholog_core.config;

import io.swagger.v3.oas.models.OpenAPI;
import com.trecholog.trecholog_core.dto.error.ErroApiResponse;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    @Bean
    OpenAPI documentacao() {
        return new OpenAPI().info(new Info().title("Trecholog API").version("1.0")
                .description("Importação, agrupamento, geocodificação, otimização e execução de entregas. "
                        + "Use cadastro e login para obter a sessão. O Swagger envia o token CSRF do cookie XSRF-TOKEN. "
                        + "Nenhum endpoint aceita usuarioId para selecionar o proprietário."))
                .components(new Components().addSecuritySchemes("sessao",
                        new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.COOKIE).name("JSESSIONID")));
    }

    @Bean
    OpenApiCustomizer segurancaDocumentacao() {
        return api -> {
            ModelConverters.getInstance().read(ErroApiResponse.class).forEach(api.getComponents()::addSchemas);
            api.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((metodo, operation) -> {
                boolean publico = path.equals("/api/health") || path.equals("/api/auth/csrf")
                        || path.equals("/api/auth/cadastrar") || path.equals("/api/auth/entrar");
                if (!publico) {
                    operation.addSecurityItem(new SecurityRequirement().addList("sessao"));
                    resposta(operation, "401", "Sessão ausente ou expirada.");
                    resposta(operation, "403", "Acesso negado ou token CSRF inválido.");
                }
                resposta(operation, "400", "Entrada inválida; consulte campos e erros de importação.");
                resposta(operation, "500", "Falha interna; informe requisicaoId ao suporte.");
                if (metodo == io.swagger.v3.oas.models.PathItem.HttpMethod.POST
                        || metodo == io.swagger.v3.oas.models.PathItem.HttpMethod.PATCH) {
                    resposta(operation, "403", "Token CSRF ausente, inválido ou expirado.");
                    resposta(operation, "415", "Content-Type incompatível com o contrato.");
                }
                if (path.startsWith("/api/rotas") || path.startsWith("/api/paradas")) {
                    resposta(operation, "404", "Recurso inexistente ou pertencente a outra conta.");
                    resposta(operation, "409", "Estado ou atualização concorrente incompatível com a operação.");
                    resposta(operation, "422", "Dados insuficientes ou coordenadas sem conexão pelas vias.");
                }
                if (path.equals("/api/auth/entrar")) resposta(operation, "401", "Email ou senha inválidos.");
                if (path.equals("/api/auth/cadastrar")) resposta(operation, "409", "Email já cadastrado.");
                if (path.endsWith("/importar")) resposta(operation, "413", "Arquivo maior que 10 MB.");
                if (path.endsWith("/otimizar")) {
                    resposta(operation, "502", "Falha ou resposta inválida do OSRM.");
                    resposta(operation, "503", "OSRM desabilitado, temporariamente bloqueado ou interrompido.");
                }
            }));
        };
    }

    private void resposta(Operation operation, String codigo, String descricao) {
        if (!operation.getResponses().containsKey(codigo)) {
            operation.getResponses().addApiResponse(codigo, new ApiResponse().description(descricao)
                    .content(new Content().addMediaType("application/json",
                            new MediaType().schema(new Schema<>().$ref("#/components/schemas/ErroApiResponse")))));
        }
    }
}
