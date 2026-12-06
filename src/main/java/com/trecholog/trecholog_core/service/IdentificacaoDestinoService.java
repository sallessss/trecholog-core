package com.trecholog.trecholog_core.service;

import com.trecholog.trecholog_core.dto.destination.EnderecoNormalizado;
import com.trecholog.trecholog_core.dto.destination.GrupoDestino;
import com.trecholog.trecholog_core.model.Encomenda;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class IdentificacaoDestinoService {

    private static final double DISTANCIA_MAXIMA_METROS = 30;
    private static final String CONFLITO_LOCALIZACAO = "Endereços potencialmente equivalentes com complemento ou localização divergentes ou incompletos.";
    private static final String CONFLITO_COORDENADAS = "Mesmo endereço textual com coordenadas distantes mais de 30 metros; não consolidado automaticamente.";
    private final NormalizacaoEnderecoService normalizacaoEnderecoService;

    public List<GrupoDestino> identificar(List<Encomenda> encomendas) {
        Map<ChaveEndereco, List<Item>> candidatos = new LinkedHashMap<>();
        encomendas.stream().sorted(Comparator.comparing(Encomenda::getCodigoRastreamento,
                Comparator.nullsLast(Comparator.naturalOrder()))).forEach(encomenda -> {
                    EnderecoNormalizado endereco = normalizacaoEnderecoService.normalizar(encomenda);
                    candidatos.computeIfAbsent(ChaveEndereco.de(endereco), chave -> new ArrayList<>())
                            .add(new Item(encomenda, endereco));
                });

        Set<ChaveEndereco> ambiguos = identificarAmbiguidades(candidatos.keySet());
        List<GrupoDestino> grupos = new ArrayList<>();

        candidatos.forEach((chave, itens) -> {
            boolean conflitoCoordenadas = coordenadasConflitantes(itens);
            boolean seguro = itens.getFirst().endereco().seguroParaAgrupar()
                    && !ambiguos.contains(chave) && !conflitoCoordenadas;
            List<String> motivos = new ArrayList<>();
            if (ambiguos.contains(chave)) {
                motivos.add(CONFLITO_LOCALIZACAO);
            }
            if (conflitoCoordenadas) {
                motivos.add(CONFLITO_COORDENADAS);
            }
            if (seguro) {
                grupos.add(criarGrupo(itens, motivos));
            } else {
                itens.forEach(item -> grupos.add(criarGrupo(List.of(item), motivos)));
            }
        });

        return List.copyOf(grupos);
    }

    private Set<ChaveEndereco> identificarAmbiguidades(Set<ChaveEndereco> chaves) {
        Map<BaseEndereco, List<ChaveEndereco>> porImovel = new HashMap<>();

        for (ChaveEndereco chave : chaves) {
            if (!chave.logradouro().isEmpty() && !chave.numero().isEmpty()) {
                porImovel.computeIfAbsent(new BaseEndereco(chave.logradouro(), chave.numero()),
                        base -> new ArrayList<>()).add(chave);
            }
        }

        Set<ChaveEndereco> ambiguos = new HashSet<>();

        for (List<ChaveEndereco> imovel : porImovel.values()) {
            for (int primeiro = 0; primeiro < imovel.size(); primeiro++) {
                for (int segundo = primeiro + 1; segundo < imovel.size(); segundo++) {
                    ChaveEndereco a = imovel.get(primeiro);
                    ChaveEndereco b = imovel.get(segundo);
                    if (podemSerEquivalentes(a, b)) {
                        ambiguos.add(a);
                        ambiguos.add(b);
                    }
                }
            }
        }

        return ambiguos;
    }

    private boolean podemSerEquivalentes(ChaveEndereco a, ChaveEndereco b) {
        return !diferentesEPreenchidos(a.cidade(), b.cidade())
                && !diferentesEPreenchidos(a.estado(), b.estado())
                && !diferentesEPreenchidos(a.complemento(), b.complemento());
    }

    private boolean diferentesEPreenchidos(String a, String b) {
        return !a.isEmpty() && !b.isEmpty() && !a.equals(b);
    }

    private boolean coordenadasConflitantes(List<Item> itens) {
        List<Coordenada> coordenadas = itens.stream().map(Item::endereco)
                .filter(endereco -> endereco.latitude() != null)
                .map(endereco -> new Coordenada(endereco.latitude(), endereco.longitude())).distinct().toList();

        for (int primeiro = 0; primeiro < coordenadas.size(); primeiro++) {
            for (int segundo = primeiro + 1; segundo < coordenadas.size(); segundo++) {
                if (distancia(coordenadas.get(primeiro), coordenadas.get(segundo)) > DISTANCIA_MAXIMA_METROS) {
                    return true;
                }
            }
        }
        return false;
    }

    private double distancia(Coordenada a, Coordenada b) {
        double diferencaLatitude = Math.toRadians(b.latitude() - a.latitude());
        double diferencaLongitude = Math.toRadians(b.longitude() - a.longitude());
        double senoLatitude = Math.sin(diferencaLatitude / 2);
        double senoLongitude = Math.sin(diferencaLongitude / 2);
        double haversine = senoLatitude * senoLatitude + Math.cos(Math.toRadians(a.latitude()))
                * Math.cos(Math.toRadians(b.latitude())) * senoLongitude * senoLongitude;
        return 2 * 6_371_000 * Math.asin(Math.sqrt(Math.min(1, haversine)));
    }

    private GrupoDestino criarGrupo(List<Item> itens, List<String> motivosAdicionais) {
        Set<String> motivos = new LinkedHashSet<>(motivosAdicionais);
        itens.forEach(item -> motivos.addAll(item.endereco().problemas()));
        EnderecoNormalizado endereco = itens.getFirst().endereco();
        EnderecoNormalizado coordenadas = itens.stream().map(Item::endereco)
                .filter(valor -> valor.latitude() != null).findFirst().orElse(endereco);

        return new GrupoDestino(endereco, coordenadas.latitude(), coordenadas.longitude(),
                itens.stream().map(Item::encomenda).toList(), !motivos.isEmpty(),
                motivos.isEmpty() ? null : String.join(" ", motivos));
    }

    private record BaseEndereco(String logradouro, String numero) {
    }

    private record ChaveEndereco(String logradouro, String numero, String complemento, String bairro, String cidade, String estado, String cep) {
        static ChaveEndereco de(EnderecoNormalizado endereco) {
            return new ChaveEndereco(endereco.logradouro(), endereco.numero(), endereco.complemento(), endereco.bairro(), endereco.cidade(), endereco.estado(), endereco.cep());
        }
    }

    private record Item(Encomenda encomenda, EnderecoNormalizado endereco) {
    }

    private record Coordenada(double latitude, double longitude) {
    }
}
