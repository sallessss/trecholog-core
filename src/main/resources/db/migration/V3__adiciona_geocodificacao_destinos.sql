ALTER TABLE destinos_fisicos
    ADD COLUMN status_geocodificacao VARCHAR(32) NOT NULL DEFAULT 'PENDENTE',
    ADD COLUMN erro_geocodificacao TEXT,
    ADD COLUMN data_geocodificacao TIMESTAMP WITH TIME ZONE,
    ADD COLUMN provedor_geocodificacao TEXT,
    ADD COLUMN chave_geocodificacao VARCHAR(64),
    ADD COLUMN versao BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_destinos_status_geocodificacao CHECK (status_geocodificacao IN (
        'PENDENTE', 'COORDENADAS_ORIGINAIS', 'COORDENADAS_EXISTENTES', 'GEOCODIFICADO',
        'NAO_ENCONTRADO', 'FALHA', 'REVISAO_NECESSARIA'
    )),
    ADD CONSTRAINT ck_destinos_geocodificacao_sucesso CHECK (
        status_geocodificacao NOT IN ('COORDENADAS_ORIGINAIS', 'COORDENADAS_EXISTENTES', 'GEOCODIFICADO')
        OR (latitude IS NOT NULL AND longitude IS NOT NULL)
    );

CREATE INDEX idx_destinos_cache_geocodificacao
    ON destinos_fisicos (chave_geocodificacao, data_geocodificacao DESC)
    WHERE chave_geocodificacao IS NOT NULL;
