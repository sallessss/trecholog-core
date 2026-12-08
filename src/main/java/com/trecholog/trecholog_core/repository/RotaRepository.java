package com.trecholog.trecholog_core.repository;

import com.trecholog.trecholog_core.model.Rota;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;

public interface RotaRepository extends JpaRepository<Rota, UUID> {

    List<Rota> findAllByUsuarioId(UUID usuarioId);

    Page<Rota> findAllByUsuarioId(UUID usuarioId, Pageable pageable);

    Optional<Rota> findByIdAndUsuarioId(UUID id, UUID usuarioId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Rota r where r.id = :id and r.usuarioId = :usuarioId")
    Optional<Rota> buscarParaExclusao(@Param("id") UUID id, @Param("usuarioId") UUID usuarioId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Rota r where r.id = :id and r.usuarioId = :usuarioId")
    Optional<Rota> buscarParaAgrupamento(@Param("id") UUID id, @Param("usuarioId") UUID usuarioId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Rota r where r.id = :id and r.usuarioId = :usuarioId")
    Optional<Rota> buscarParaGeocodificacao(@Param("id") UUID id, @Param("usuarioId") UUID usuarioId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Rota r where r.id = :id and r.usuarioId = :usuarioId")
    Optional<Rota> buscarParaOtimizacao(@Param("id") UUID id, @Param("usuarioId") UUID usuarioId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Rota r where r.id = :id and r.usuarioId = :usuarioId")
    Optional<Rota> buscarParaExecucao(@Param("id") UUID id, @Param("usuarioId") UUID usuarioId);

    @Query("""
            select count(r) > 0 from Rota r
            where r.usuarioId = :usuarioId
              and lower(trim(r.identificadorOriginal)) = lower(:identificadorOriginal)
            """)

    boolean existeImportacao(@Param("usuarioId") UUID usuarioId, @Param("identificadorOriginal") String identificadorOriginal);
}
