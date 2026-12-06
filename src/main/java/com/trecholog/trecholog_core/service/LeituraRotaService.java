package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.importing.LinhaImportacao;
import com.trecholog.trecholog_core.dto.importing.ProblemaImportacaoResponse;
import com.trecholog.trecholog_core.exception.ImportacaoException;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class LeituraRotaService {

    public static final List<String> COLUNAS = List.of("AT ID", "Sequence", "Stop", "SPX TN", "Destination Address", "Bairro", "City", "Zipcode/Postal code", "Latitude", "Longitude");
    private static final long TAMANHO_MAXIMO = 10L * 1024 * 1024;
    private static final int MAXIMO_REGISTROS = 10_000;

    public List<LinhaImportacao> ler(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw ImportacaoException.arquivoInvalido("Envie um arquivo CSV ou XLSX com registros.");
        }
        if (arquivo.getSize() > TAMANHO_MAXIMO) {
            throw new ImportacaoException(HttpStatus.CONTENT_TOO_LARGE, "O arquivo deve ter no máximo 10 MB.", List.of());
        }
        String nome = arquivo.getOriginalFilename() == null ? "" : arquivo.getOriginalFilename().toLowerCase(Locale.ROOT);

        try {
            List<LinhaImportacao> linhas;
            if (nome.endsWith(".csv")) {
                linhas = lerCsv(arquivo);
            } else if (nome.endsWith(".xlsx")) {
                linhas = lerXlsx(arquivo);
            } else {
                throw ImportacaoException.arquivoInvalido("Formato não suportado. Envie um arquivo .csv ou .xlsx.");
            }
            if (linhas.isEmpty()) {
                throw ImportacaoException.arquivoInvalido("O arquivo contém cabeçalho, mas não possui encomendas.");
            }
            return List.copyOf(linhas);
        } catch (ImportacaoException exception) {
            throw exception;
        } catch (IOException | RuntimeException exception) {
            throw ImportacaoException.arquivoInvalido("Não foi possível ler o arquivo. Verifique o formato e sua integridade; CSV deve usar UTF-8.");
        }
    }

    private List<LinhaImportacao> lerCsv(MultipartFile arquivo) throws IOException {
        String texto = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(arquivo.getBytes())).toString();
        if (texto.startsWith("\uFEFF")) {
            texto = texto.substring(1);
        }
        String cabecalho = texto.lines().findFirst().orElse("");
        long virgulas = cabecalho.chars().filter(c -> c == ',').count();
        long pontosVirgulas = cabecalho.chars().filter(c -> c == ';').count();
        char separador = pontosVirgulas > virgulas ? ';' : ',';
        CSVFormat formato = CSVFormat.RFC4180.builder().setDelimiter(separador)
                .setIgnoreEmptyLines(false).get();

        try (CSVParser parser = formato.parse(new StringReader(texto))) {
            var registros = parser.iterator();
            if (!registros.hasNext()) {
                throw ImportacaoException.arquivoInvalido("O arquivo não possui cabeçalho.");
            }
            List<String> colunas = validarCabecalho(registros.next().toList());
            List<LinhaImportacao> linhas = new ArrayList<>();
            int numeroLinha = (int) parser.getCurrentLineNumber() + 1;
            while (registros.hasNext()) {
                CSVRecord registro = registros.next();
                adicionarLinha(linhas, numeroLinha, colunas, registro.toList());
                numeroLinha = (int) parser.getCurrentLineNumber() + 1;
            }
            return linhas;
        }
    }

    private List<LinhaImportacao> lerXlsx(MultipartFile arquivo) throws IOException {
        try (var entrada = arquivo.getInputStream(); var workbook = new XSSFWorkbook(entrada)) {
            if (workbook.getNumberOfSheets() != 1) {
                throw ImportacaoException.arquivoInvalido("A planilha deve possuir exatamente uma aba de rota.");
            }
            
            var aba = workbook.getSheetAt(0);
            Row cabecalho = aba.getRow(0);

            if (cabecalho == null) {
                throw ImportacaoException.arquivoInvalido("A primeira linha deve conter o cabeçalho da rota.");
            }

            DataFormatter formato = new DataFormatter(Locale.US, true);
            List<String> colunas = validarCabecalho(lerCelulas(cabecalho, formato));
            List<LinhaImportacao> linhas = new ArrayList<>();

            for (Row registro : aba) {
                if (registro.getRowNum() > 0) {
                    adicionarLinha(linhas, registro.getRowNum() + 1, colunas,
                            lerCelulas(registro, formato));
                }
            }

            return linhas;
        }
    }

    private List<String> lerCelulas(Row linha, DataFormatter formato) {
        List<String> valores = new ArrayList<>();
        int quantidade = Math.max(COLUNAS.size(), linha.getLastCellNum());

        for (int indice = 0; indice < quantidade; indice++) {
            Cell celula = linha.getCell(indice);
            valores.add(lerCelula(celula, formato));
        }

        while (valores.size() > COLUNAS.size() && valores.getLast().isBlank()) {
            valores.removeLast();
        }

        return valores;
    }

    private String lerCelula(Cell celula, DataFormatter formato) {
        if (celula == null) {
            return "";
        }

        return switch (celula.getCellType()) {
            case STRING -> celula.getStringCellValue();
            case BLANK -> "";
            case NUMERIC -> {
                String valor = ((XSSFCell) celula).getRawValue();
                String formatado = formato.formatCellValue(celula);
                boolean formatoGeral = "General".equals(celula.getCellStyle().getDataFormatString());
                yield formatoGeral ? valor : formatado;
            }

            default -> throw new ImportacaoException(HttpStatus.BAD_REQUEST,
                    "A planilha contém fórmula, erro ou tipo de célula não suportado.",
                    List.of(new ProblemaImportacaoResponse(celula.getRowIndex() + 1,
                            "coluna " + (celula.getColumnIndex() + 1), "Use um valor textual ou numérico, sem fórmulas.")));
        };
    }

    private List<String> validarCabecalho(List<String> cabecalho) {
        Map<String, String> esperadas = new HashMap<>();
        COLUNAS.forEach(coluna -> esperadas.put(normalizarCabecalho(coluna), coluna));

        List<String> colunas = new ArrayList<>();
        for (String coluna : cabecalho) {
            String esperada = esperadas.get(normalizarCabecalho(coluna));
            if (esperada == null || colunas.contains(esperada)) {
                throw ImportacaoException.arquivoInvalido("Cabeçalho inválido: coluna desconhecida ou repetida '" + coluna + "'.");
            }
            colunas.add(esperada);
        }
        List<String> ausentes = COLUNAS.stream().filter(coluna -> !colunas.contains(coluna)).toList();

        if (!ausentes.isEmpty()) {
            throw ImportacaoException.arquivoInvalido("Colunas obrigatórias ausentes: " + String.join(", ", ausentes) + ".");
        }

        return colunas;
    }

    private String normalizarCabecalho(String valor) {
        return valor.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private void adicionarLinha(List<LinhaImportacao> linhas, int numero, List<String> colunas, List<String> valores) {
        if (valores.stream().allMatch(String::isBlank)) {
            return;
        }

        if (valores.size() != colunas.size()) {
            throw new ImportacaoException(HttpStatus.BAD_REQUEST, "Quantidade de colunas inválida.",
                    List.of(new ProblemaImportacaoResponse(numero, "arquivo", "Cada registro deve possuir as 10 colunas do cabeçalho.")));
        }

        if (linhas.size() >= MAXIMO_REGISTROS) {
            throw ImportacaoException.arquivoInvalido("O arquivo deve conter no máximo 10.000 encomendas.");
        }

        Map<String, String> campos = new HashMap<>();
        for (int indice = 0; indice < colunas.size(); indice++) {
            campos.put(colunas.get(indice), valores.get(indice));
        }

        linhas.add(new LinhaImportacao(numero, Map.copyOf(campos)));
    }
}
