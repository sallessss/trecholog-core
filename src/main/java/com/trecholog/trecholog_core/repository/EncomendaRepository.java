package com.trecholog.trecholog_core.repository;

import com.trecholog.trecholog_core.model.Encomenda;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EncomendaRepository extends JpaRepository<Encomenda, UUID> {

    List<Encomenda> findAllByRotaId(UUID rotaId);

    long countByDestinoFisicoId(UUID destinoFisicoId);
}
