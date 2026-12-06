package com.trecholog.trecholog_core.model;

import com.trecholog.trecholog_core.enums.StatusRota;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rotas")
@Getter
@Setter
@NoArgsConstructor
public class Rota {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Setter(AccessLevel.NONE)
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID usuarioId;

    @Column(nullable = false)
    private String nome;

    @Column(columnDefinition = "text", updatable = false)
    private String identificadorOriginal;

    private Double latitudeOrigem;

    private Double longitudeOrigem;

    private Double distanciaEstimada;

    private Double duracaoEstimada;

    private Double distanciaOriginalEstimada;

    private Double duracaoOriginalEstimada;

    private Instant dataOtimizacao;

    @Column(columnDefinition = "text")
    private String provedorOtimizacao;

    private String perfilOtimizacao;

    @Column(columnDefinition = "text")
    private String trajetoRoteado;

    @Column(nullable = false)
    private boolean limiteIteracoesAtingido;

    @Version
    @Column(nullable = false)
    @Setter(AccessLevel.NONE)
    private long versao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusRota status = StatusRota.PENDENTE;

    @Column(nullable = false, updatable = false)
    @Setter(AccessLevel.NONE)
    private Instant dataCriacao;

    private Instant dataInicio;

    private Instant dataConclusao;

    @PrePersist
    void registrarData() {
        dataCriacao = Instant.now();
    }
}
