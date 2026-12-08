package com.trecholog.trecholog_core.controller;

import com.trecholog.trecholog_core.dto.route.PaginaRotasResponse;
import com.trecholog.trecholog_core.dto.route.RotaDetalheResponse;
import com.trecholog.trecholog_core.security.UsuarioAutenticado;
import com.trecholog.trecholog_core.service.RotaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.UUID;

@RestController
@RequestMapping("/api/rotas")
@RequiredArgsConstructor
@Tag(name = "Rotas")
public class RotaController {

    private final RotaService rotaService;

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Exclui uma rota da conta autenticada e suas encomendas e paradas", description = "Exclusão definitiva e atômica. Rotas em andamento não podem ser excluídas.")
    @ApiResponse(responseCode = "204", description = "Rota e registros vinculados excluídos")
    @ApiResponse(responseCode = "404", description = "Rota não encontrada para a conta autenticada")
    @ApiResponse(responseCode = "409", description = "Rota em andamento")
    public void excluir(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        rotaService.excluir(id, usuario.getId());
    }

    @GetMapping
    @Operation(summary = "Lista somente as rotas da conta autenticada")
    public PaginaRotasResponse listar(@Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario, @RequestParam(defaultValue = "0") @Min(value = 0, message = "O valor mínimo é {value}.") int pagina, @RequestParam(defaultValue = "20") @Min(value = 1, message = "O valor mínimo é {value}.") @Max(value = 100, message = "O valor máximo é {value}.") int tamanho) {
        return rotaService.listar(usuario.getId(), pagina, tamanho);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta a rota e suas encomendas, preservando os dados originais da transportadora")
    public RotaDetalheResponse detalhar(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return rotaService.detalhar(id, usuario.getId());
    }
}
