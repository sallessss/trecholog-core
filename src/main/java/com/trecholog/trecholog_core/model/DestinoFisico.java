package com.trecholog.trecholog_core.model;

import com.trecholog.trecholog_core.enums.StatusDestinoFisico;
import com.trecholog.trecholog_core.enums.StatusGeocodificacao;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "destinos_fisicos")
@Getter
@Setter
@NoArgsConstructor
public class DestinoFisico {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Setter(AccessLevel.NONE)
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID rotaId;

    @Column(columnDefinition = "text")
    private String enderecoNormalizado;

    @Column(columnDefinition = "text")
    private String logradouro;

    @Column(columnDefinition = "text")
    private String numero;

    @Column(columnDefinition = "text")
    private String complemento;

    @Column(columnDefinition = "text")
    private String bairro;

    @Column(columnDefinition = "text")
    private String cidade;

    @Column(columnDefinition = "text")
    private String estado;

    @Column(columnDefinition = "text")
    private String cep;

    private Double latitude;

    private Double longitude;

    private Integer ordemOriginal;

    private Integer ordemOtimizada;

    private Double tempoEstimadoSegundos;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusDestinoFisico status = StatusDestinoFisico.PENDENTE;

    @Column(columnDefinition = "text")
    private String motivoNaoRealizacao;

    @Column(nullable = false)
    private boolean necessitaRevisao;

    @Column(columnDefinition = "text")
    private String motivoRevisao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private StatusGeocodificacao statusGeocodificacao = StatusGeocodificacao.PENDENTE;

    @Column(columnDefinition = "text")
    private String erroGeocodificacao;

    private Instant dataGeocodificacao;

    @Column(columnDefinition = "text")
    private String provedorGeocodificacao;

    @Column(length = 64)
    private String chaveGeocodificacao;

    @Version
    @Column(nullable = false)
    @Setter(AccessLevel.NONE)
    private long versao;
}
