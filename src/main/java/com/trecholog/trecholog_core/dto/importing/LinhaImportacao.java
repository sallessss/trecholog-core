package com.trecholog.trecholog_core.dto.importing;

import java.util.Map;

public record LinhaImportacao(int linha, Map<String, String> valores) {
}
