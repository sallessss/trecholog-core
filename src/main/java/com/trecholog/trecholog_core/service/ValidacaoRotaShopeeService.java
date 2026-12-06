package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.importing.DadosImportacao;
import com.trecholog.trecholog_core.dto.importing.LinhaImportacao;
import com.trecholog.trecholog_core.dto.importing.ProblemaImportacaoResponse;
import com.trecholog.trecholog_core.exception.ImportacaoException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ValidacaoRotaShopeeService {

    public DadosImportacao validar(List<LinhaImportacao> linhas) {
        List<ProblemaImportacaoResponse> erros = new ArrayList<>();
        List<ProblemaImportacaoResponse> avisos = new ArrayList<>();
        Map<String, Integer> codigos = new HashMap<>();
        String identificador = linhas.getFirst().valores().get("AT ID");

        for (LinhaImportacao linha : linhas) {
            validarIdentificacao(linha, identificador, codigos, erros);
            validarSequencia(linha, "Sequence", avisos);
            validarSequencia(linha, "Stop", avisos);
            boolean coordenadasValidas = validarCoordenadas(linha, avisos);

            if (ausente(linha.valores().get("Destination Address"))) {
                adicionar(coordenadasValidas ? avisos : erros, linha, "Destination Address", "Endereço ausente. Sem endereço, o registro precisa de latitude e longitude válidas.");
            }

            for (String campo : List.of("Bairro", "City", "Zipcode/Postal code")) {
                if (ausente(linha.valores().get(campo))) {
                    adicionar(avisos, linha, campo, "Dado ausente; o valor original será preservado.");
                }
            }

            linha.valores().forEach((campo, valor) -> {
                if (valor.indexOf('\0') >= 0) {
                    adicionar(erros, linha, campo, "O campo contém caractere nulo não suportado pelo banco.");
                }
            });
        }

        if (!erros.isEmpty()) {
            throw new ImportacaoException(HttpStatus.UNPROCESSABLE_CONTENT, "Importação rejeitada. Corrija os registros indicados; nenhuma encomenda foi importada.", erros);
        }

        return new DadosImportacao(identificador, List.copyOf(linhas), List.copyOf(avisos));
    }

    private void validarIdentificacao(LinhaImportacao linha, String identificador, Map<String, Integer> codigos, List<ProblemaImportacaoResponse> erros) {
        String rota = linha.valores().get("AT ID");

        if (ausente(rota)) {
            adicionar(erros, linha, "AT ID", "Informe o identificador original da rota.");
        } else if (!rota.strip().equalsIgnoreCase(identificador.strip())) {
            adicionar(erros, linha, "AT ID", "O arquivo deve conter registros de uma única rota.");
        }

        String codigo = linha.valores().get("SPX TN").strip();
        if (ausente(codigo) || !codigo.matches("[A-Za-z0-9][A-Za-z0-9_-]*")) {
            adicionar(erros, linha, "SPX TN", "Informe um código de encomenda com letras, números, hífen ou sublinhado, sem espaços internos.");
        } else {
            Integer primeiraLinha = codigos.putIfAbsent(codigo.toUpperCase(Locale.ROOT), linha.linha());
            if (primeiraLinha != null) {
                adicionar(erros, linha, "SPX TN", "Código repetido no arquivo; primeira ocorrência na linha " + primeiraLinha + ".");
            }
        }
    }

    private void validarSequencia(LinhaImportacao linha, String campo, List<ProblemaImportacaoResponse> avisos) {
        String valor = linha.valores().get(campo);

        if (ausente(valor)) {
            adicionar(avisos, linha, campo, "Dado ausente; a encomenda será preservada sem essa informação.");
            return;
        }

        try {
            BigDecimal numero = new BigDecimal(valor.strip().replace(',', '.')).stripTrailingZeros();
            if (numero.signum() < 0 || numero.scale() > 0 || numero.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) > 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException exception) {
            adicionar(avisos, linha, campo, "Esperado um inteiro não negativo; o valor original será preservado para revisão.");
        }
    }

    private boolean validarCoordenadas(LinhaImportacao linha, List<ProblemaImportacaoResponse> avisos) {
        boolean latitudeValida = coordenadaValida(linha.valores().get("Latitude"), 90);
        boolean longitudeValida = coordenadaValida(linha.valores().get("Longitude"), 180);

        if (!latitudeValida || !longitudeValida) {
            adicionar(avisos, linha, "Latitude/Longitude", "Coordenadas ausentes, incompletas ou inválidas; os originais serão preservados. O destino precisará de geocodificação ou correção.");
        }

        return latitudeValida && longitudeValida;
    }

    private boolean coordenadaValida(String valor, int limite) {
        if (ausente(valor)) {
            return false;
        }

        try {
            double numero = Double.parseDouble(valor.strip().replace(',', '.'));
            return Double.isFinite(numero) && numero >= -limite && numero <= limite;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private boolean ausente(String valor) {
        return valor == null || valor.isBlank() || valor.strip().equals("-");
    }

    private void adicionar(List<ProblemaImportacaoResponse> problemas, LinhaImportacao linha, String campo, String mensagem) {
        problemas.add(new ProblemaImportacaoResponse(linha.linha(), campo, mensagem));
    }
}
