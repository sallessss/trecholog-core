package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.destination.EnderecoNormalizado;
import com.trecholog.trecholog_core.model.Encomenda;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class NormalizacaoEnderecoService {

    private static final String NUMERO = "\\d+(?:\\s?[a-z])?(?=\\s|,|$)";
    private static final Pattern NUMERO_COM_COMPLEMENTO = Pattern.compile("^(" + NUMERO + ")(?:\\s+(.+))?$");
    private static final Pattern NUMERO_EXPLICITO = Pattern.compile("^(.+?)\\s+(?:n|numero)\\s*(" + NUMERO + ")(?:\\s+(.+))?$");
    private static final Pattern NUMERO_FINAL = Pattern.compile("^(.+?)\\s+(" + NUMERO + ")$");
    private static final Pattern INICIO_COMPLEMENTO = Pattern.compile("\\s+(?=(?:apartamento|apto|apt|ap|casa|bloco|bl|fundos|frente|loja|sala|sobrado|lote|quadra)(?:\\b|(?=\\d)))");
    private static final Map<String, String> TIPOS_LOGRADOURO = Map.ofEntries(
            Map.entry("r", "rua"), Map.entry("av", "avenida"), Map.entry("tv", "travessa"),
            Map.entry("trv", "travessa"), Map.entry("al", "alameda"), Map.entry("est", "estrada"),
            Map.entry("rod", "rodovia"), Map.entry("pca", "praca"));
    private static final Map<String, String> ESTADOS = Stream.of(
            "ac:acre", "al:alagoas", "ap:amapa", "am:amazonas", "ba:bahia", "ce:ceara",
            "df:distrito federal", "es:espirito santo", "go:goias", "ma:maranhao",
            "mt:mato grosso", "ms:mato grosso do sul", "mg:minas gerais", "pa:para",
            "pb:paraiba", "pr:parana", "pe:pernambuco", "pi:piaui", "rj:rio de janeiro",
            "rn:rio grande do norte", "rs:rio grande do sul", "ro:rondonia", "rr:roraima",
            "sc:santa catarina", "sp:sao paulo", "se:sergipe", "to:tocantins")
            .map(valor -> valor.split(":"))
            .collect(Collectors.toUnmodifiableMap(valor -> valor[1], valor -> valor[0]));

    public EnderecoNormalizado normalizar(Encomenda encomenda) {
        List<String> problemas = new ArrayList<>();
        PartesEndereco partes = extrairEndereco(limpar(encomenda.getEnderecoOriginal()));
        String logradouro = normalizarLogradouro(partes.logradouro());
        String numero = partes.numero().replaceAll("\\s", "").replaceFirst("^0+(?=\\d)", "");
        String complemento = normalizarComplemento(partes.complemento());
        String bairro = texto(encomenda.getBairroOriginal());
        String cidade = texto(encomenda.getCidadeOriginal());
        String estado = texto(encomenda.getEstadoOriginal());
        estado = ESTADOS.getOrDefault(estado, estado);
        String cep = limpar(encomenda.getCepOriginal()).replaceAll("[\\s.-]", "");

        boolean enderecoSeguro = validarEndereco(logradouro, numero, complemento, bairro, cidade, estado, cep, problemas);
        Double latitude = coordenada(encomenda.getLatitudeOriginal(), 90);
        Double longitude = coordenada(encomenda.getLongitudeOriginal(), 180);

        if (latitude == null || longitude == null) {
            if (!limpar(encomenda.getLatitudeOriginal()).isEmpty() || !limpar(encomenda.getLongitudeOriginal()).isEmpty()) {
                problemas.add("Coordenadas originais inválidas ou incompletas; precisam de correção ou geocodificação.");
            }
            latitude = null;
            longitude = null;
        }

        String endereco = numero.isEmpty() ? texto(encomenda.getEnderecoOriginal())
                : Stream.of(logradouro, numero, complemento, bairro, cidade, estado, cep)
                        .filter(valor -> !valor.isEmpty()).collect(Collectors.joining(", "));

        return new EnderecoNormalizado(endereco, logradouro, numero, complemento, bairro, cidade, estado, cep, latitude, longitude, enderecoSeguro, List.copyOf(problemas));
    }

    private PartesEndereco extrairEndereco(String endereco) {
        if (endereco.contains(",")) {
            String[] partes = endereco.split("\\s*,\\s*", -1);
            String numeroEComplemento = partes[1].replaceFirst("^(?:numero|n)\\s*", "");
            var numero = NUMERO_COM_COMPLEMENTO.matcher(numeroEComplemento);
            
            if (numero.matches()) {
                String complemento = numero.group(2) == null ? "" : numero.group(2);
                for (int indice = 2; indice < partes.length; indice++) {
                    complemento += " " + partes[indice];
                }
                return new PartesEndereco(partes[0], numero.group(1), complemento);
            }

            PartesEndereco principal = extrairEndereco(partes[0]);
            if (!principal.numero().isEmpty()) {
                String complemento = principal.complemento();
                for (int indice = 1; indice < partes.length; indice++) {
                    complemento += " " + partes[indice];
                }
                return new PartesEndereco(principal.logradouro(), principal.numero(), complemento);
            }
            return new PartesEndereco(partes[0], "", "");
        }

        var explicito = NUMERO_EXPLICITO.matcher(endereco);

        if (explicito.matches()) {
            return new PartesEndereco(explicito.group(1), explicito.group(2),
                    explicito.group(3) == null ? "" : explicito.group(3));
        }

        var inicioComplemento = INICIO_COMPLEMENTO.matcher(endereco);
        String principal = endereco;
        String complemento = "";

        if (inicioComplemento.find()) {
            principal = endereco.substring(0, inicioComplemento.start());
            complemento = endereco.substring(inicioComplemento.end());
        }

        var numeroFinal = NUMERO_FINAL.matcher(principal);

        if (numeroFinal.matches()) {
            return new PartesEndereco(numeroFinal.group(1), numeroFinal.group(2), complemento);
        }

        return new PartesEndereco(endereco, "", "");
    }

    private boolean validarEndereco(String logradouro, String numero, String complemento, String bairro, String cidade, String estado, String cep, List<String> problemas) {
        if (logradouro.isEmpty() || numero.isEmpty()
                || logradouro.matches("rua|avenida|travessa|estrada|alameda|rodovia|praca")) {
            problemas.add("Não foi possível identificar com segurança o logradouro e o número do imóvel.");
        }

        if (!complemento.isEmpty() && !complemento.matches(
                "(?:apartamento|casa|bloco|fundos|frente|loja|sala|sobrado|lote|quadra)(?: .*|$)")) {
            problemas.add("Complemento não reconhecido; é necessário revisar a unidade de entrega.");
        }

        if (cidade.isEmpty() || !(cep.matches("\\d{8}") || (!bairro.isEmpty() && !estado.isEmpty()))) {
            problemas.add("Localização insuficiente para confirmar equivalência: informe cidade e CEP, ou cidade, bairro e estado.");
        }

        if (!cep.isEmpty() && !cep.matches("\\d{8}")) {
            problemas.add("CEP inválido para comparação automática.");
        }

        if (!estado.isEmpty() && !ESTADOS.containsValue(estado)) {
            problemas.add("Estado não reconhecido para comparação automática.");
        }
        return problemas.isEmpty();
    }

    private String normalizarLogradouro(String valor) {
        String logradouro = texto(valor);
        String[] palavras = logradouro.split(" ", 2);
        String tipo = TIPOS_LOGRADOURO.getOrDefault(palavras[0], palavras[0]);

        return (tipo + (palavras.length == 2 ? " " + palavras[1] : ""))
                .replaceAll("\\bdr\\b", "doutor").replaceAll("\\bdra\\b", "doutora")
                .replaceAll("\\bprof\\b", "professor").replaceAll("\\bprofa\\b", "professora");
    }

    private String normalizarComplemento(String valor) {
        return texto(valor).replaceAll("\\b(?:apartamento|apto|apt|ap)\\s*(?=\\d)", "apartamento ")
                .replaceAll("\\b(?:apto|apt|ap)\\b", "apartamento")
                .replaceAll("\\bbl\\b", "bloco").replaceAll("\\s+", " ").strip();
    }

    private Double coordenada(String valor, int limite) {
        try {
            double numero = Double.parseDouble(valor == null ? "" : valor.strip().replace(',', '.'));
            return Double.isFinite(numero) && Math.abs(numero) <= limite ? numero : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String limpar(String valor) {
        if (valor == null || valor.isBlank() || valor.strip().equals("-")) {
            return "";
        }

        return Normalizer.normalize(valor, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT).replaceAll("[.º°]", " ").replaceAll("\\s+", " ").strip();
    }

    private String texto(String valor) {
        return limpar(valor).replaceAll("[^a-z0-9]+", " ").strip();
    }

    private record PartesEndereco(String logradouro, String numero, String complemento) {
    }
}
