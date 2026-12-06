package com.trecholog.trecholog_core.dto.route;

import java.util.List;

public record PaginaRotasResponse(List<RotaResumoResponse> rotas, int pagina, int tamanho, long totalElementos, int totalPaginas) {
}
