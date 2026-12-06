package com.trecholog.trecholog_core.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "encomendas")
@Getter
@Setter
@NoArgsConstructor
public class Encomenda {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Setter(AccessLevel.NONE)
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID rotaId;

    @Column(columnDefinition = "text", updatable = false)
    private String identificadorOriginal;

    @Column(columnDefinition = "text", updatable = false)
    private String sequenceOriginal;

    @Column(columnDefinition = "text", updatable = false)
    private String stopOriginal;

    @Column(nullable = false, columnDefinition = "text", updatable = false)
    private String codigoRastreamento;

    @Column(columnDefinition = "text", updatable = false)
    private String enderecoOriginal;

    @Column(columnDefinition = "text", updatable = false)
    private String bairroOriginal;

    @Column(columnDefinition = "text", updatable = false)
    private String cidadeOriginal;

    @Column(columnDefinition = "text", updatable = false)
    private String estadoOriginal;

    @Column(columnDefinition = "text", updatable = false)
    private String cepOriginal;

    @Column(columnDefinition = "text", updatable = false)
    private String latitudeOriginal;

    @Column(columnDefinition = "text", updatable = false)
    private String longitudeOriginal;

    private UUID destinoFisicoId;

    @Column(nullable = false, updatable = false)
    @Setter(AccessLevel.NONE)
    private Instant dataImportacao;

    @PrePersist
    void registrarData() {
        dataImportacao = Instant.now();
    }
}
