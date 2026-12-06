package com.trecholog.trecholog_core.repository;

import com.trecholog.trecholog_core.model.Rota;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface RotaRepository extends JpaRepository<Rota, UUID> {

    List<Rota> findAllByUsuarioId(UUID usuarioId);

    @Query("""
            select count(r) > 0 from Rota r
            where r.usuarioId = :usuarioId
              and lower(trim(r.identificadorOriginal)) = lower(:identificadorOriginal)
            """)

    boolean existeImportacao(@Param("usuarioId") UUID usuarioId, @Param("identificadorOriginal") String identificadorOriginal);
}
