package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.importing.ImportacaoRotaResponse;
import com.trecholog.trecholog_core.exception.ImportacaoException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ImportacaoRotaService {

    private final LeituraRotaService leituraRotaService;
    private final ValidacaoRotaShopeeService validacaoRotaShopeeService;
    private final PersistenciaImportacaoService persistenciaImportacaoService;

    public ImportacaoRotaResponse importar(MultipartFile arquivo, UUID usuarioId, String nome) {
        String nomeRota = nome == null || nome.isBlank() ? "Rota importada" : nome.strip();

        if (nomeRota.length() > 255 || nomeRota.indexOf('\0') >= 0) {
            throw ImportacaoException.arquivoInvalido("O nome da rota deve ter até 255 caracteres, sem caractere nulo.");
        }

        var linhas = leituraRotaService.ler(arquivo);
        var dados = validacaoRotaShopeeService.validar(linhas);

        return persistenciaImportacaoService.persistir(usuarioId, nomeRota, dados);
    }
}
