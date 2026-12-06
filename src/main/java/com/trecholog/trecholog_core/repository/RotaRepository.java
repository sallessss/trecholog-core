package com.trecholog.trecholog_core.repository;

import com.trecholog.trecholog_core.model.Rota;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RotaRepository extends JpaRepository<Rota, UUID> {

    List<Rota> findAllByUsuarioId(UUID usuarioId);
}
