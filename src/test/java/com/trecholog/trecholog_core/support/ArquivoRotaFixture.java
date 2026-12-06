package com.trecholog.trecholog_core.support;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class ArquivoRotaFixture {

    public static final String CABECALHO = "AT ID,Sequence,Stop,SPX TN,Destination Address,Bairro,City,Zipcode/Postal code,Latitude,Longitude";
    public static final String LINHA_VALIDA = "AT001,1,8,BR001,\"Rua São José, 120, Apartamento 201\",Centro,São Paulo,01001-000,-23.5500000,-46.6300000";

    private ArquivoRotaFixture() {
    }

    public static MockMultipartFile csv(String... linhas) {
        return texto("rota.csv", CABECALHO + "\n" + String.join("\n", linhas));
    }

    public static MockMultipartFile texto(String nome, String conteudo) {
        return new MockMultipartFile("arquivo", nome, "text/csv", conteudo.getBytes(StandardCharsets.UTF_8));
    }

    public static MockMultipartFile xlsx() throws IOException {
        try (var workbook = new XSSFWorkbook(); var saida = new ByteArrayOutputStream()) {
            var aba = workbook.createSheet("Rota");
            var cabecalho = aba.createRow(0);
            String[] colunas = CABECALHO.split(",");
            for (int i = 0; i < colunas.length; i++) {
                cabecalho.createCell(i).setCellValue(colunas[i]);
            }
            var linha = aba.createRow(1);
            List<String> valores = List.of("AT001", "-", "", "000123BR", "  Rua São José, 120  ",
                    "Centro", "São Paulo", "01001000", "-23.55000000001", "-46.63000000001");
            for (int i = 0; i < valores.size(); i++) {
                linha.createCell(i).setCellValue(valores.get(i));
            }
            linha.getCell(1).setCellValue(1);
            linha.getCell(8).setCellValue(-23.55000000001);
            linha.getCell(9).setCellValue(-46.63000000001);
            linha.getCell(7).setCellValue(1001000);
            var estilo = workbook.createCellStyle();
            estilo.setDataFormat(workbook.createDataFormat().getFormat("00000000"));
            linha.getCell(7).setCellStyle(estilo);
            workbook.write(saida);
            return new MockMultipartFile("arquivo", "rota.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", saida.toByteArray());
        }
    }
}
