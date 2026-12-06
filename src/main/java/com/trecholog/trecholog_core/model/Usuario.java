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
@Table(name = "usuarios")
@Getter
@Setter
@NoArgsConstructor
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Setter(AccessLevel.NONE)
    private UUID id;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(nullable = false, columnDefinition = "text")
    private String senha;

    @Column(nullable = false, updatable = false)
    @Setter(AccessLevel.NONE)
    private Instant dataCadastro;

    @PrePersist
    void registrarData() {
        dataCadastro = Instant.now();
    }
}
