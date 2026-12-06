package com.trecholog.trecholog_core.dto.destination;

import java.util.List;

public record EnderecoNormalizado(String endereco, String logradouro, String numero, String complemento,
                                  String bairro, String cidade, String estado, String cep,
                                  Double latitude, Double longitude, boolean seguroParaAgrupar,
                                  List<String> problemas) {
}
