package com.trecholog.trecholog_core.util;

import com.trecholog.trecholog_core.dto.geocoding.ConsultaGeocodificacao;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class ChaveGeocodificacaoUtil {

    private ChaveGeocodificacaoUtil() {
    }

    public static String gerar(ConsultaGeocodificacao consulta, String provedor) {
        try {
            String valor = String.join("\n", provedor, "br", consulta.logradouro(), consulta.numero(),
                    consulta.cidade(), consulta.estado(), consulta.cep(), consulta.bairro());
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(valor.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 não está disponível.", exception);
        }
    }
}
