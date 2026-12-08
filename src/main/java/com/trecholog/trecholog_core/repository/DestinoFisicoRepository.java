package com.trecholog.trecholog_core.repository;

import com.trecholog.trecholog_core.model.DestinoFisico;
import com.trecholog.trecholog_core.enums.StatusGeocodificacao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface DestinoFisicoRepository extends JpaRepository<DestinoFisico, UUID> {

    List<DestinoFisico> findAllByRotaId(UUID rotaId);

    @Modifying
    @Query("delete from DestinoFisico d where d.rotaId = :rotaId")
    void excluirPorRotaId(@Param("rotaId") UUID rotaId);

    @Query("select d.rotaId from DestinoFisico d where d.id = :id")
    Optional<UUID> buscarRotaId(@Param("id") UUID id);

    @Modifying
    @Query("update DestinoFisico d set d.ordemOtimizada = null, d.tempoEstimadoSegundos = null where d.rotaId = :rotaId")
    void limparOtimizacao(@Param("rotaId") UUID rotaId);

    Optional<DestinoFisico> findFirstByChaveGeocodificacaoAndStatusGeocodificacaoInOrderByDataGeocodificacaoDesc(
            String chaveGeocodificacao, Collection<StatusGeocodificacao> statusGeocodificacao);
}
