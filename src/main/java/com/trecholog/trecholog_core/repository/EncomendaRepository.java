package com.trecholog.trecholog_core.repository;

import com.trecholog.trecholog_core.model.Encomenda;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface EncomendaRepository extends JpaRepository<Encomenda, UUID> {

    List<Encomenda> findAllByRotaId(UUID rotaId);

    @Modifying
    @Query("delete from Encomenda e where e.rotaId = :rotaId")
    void excluirPorRotaId(@Param("rotaId") UUID rotaId);

    long countByDestinoFisicoId(UUID destinoFisicoId);
}
