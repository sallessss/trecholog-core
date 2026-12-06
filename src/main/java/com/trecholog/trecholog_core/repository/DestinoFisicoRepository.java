package com.trecholog.trecholog_core.repository;

import com.trecholog.trecholog_core.model.DestinoFisico;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DestinoFisicoRepository extends JpaRepository<DestinoFisico, UUID> {

    List<DestinoFisico> findAllByRotaId(UUID rotaId);
}
