ALTER TABLE rotas
    ADD COLUMN versao BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN distancia_original_estimada DOUBLE PRECISION,
    ADD COLUMN duracao_original_estimada DOUBLE PRECISION,
    ADD COLUMN data_otimizacao TIMESTAMP WITH TIME ZONE,
    ADD COLUMN provedor_otimizacao TEXT,
    ADD COLUMN perfil_otimizacao VARCHAR(255),
    ADD COLUMN limite_iteracoes_atingido BOOLEAN NOT NULL DEFAULT FALSE,
    ADD CONSTRAINT ck_rotas_distancia_original CHECK (distancia_original_estimada >= 0),
    ADD CONSTRAINT ck_rotas_duracao_original CHECK (duracao_original_estimada >= 0);
