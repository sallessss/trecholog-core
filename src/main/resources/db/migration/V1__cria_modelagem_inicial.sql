CREATE TABLE usuarios (
    id UUID PRIMARY KEY,
    nome VARCHAR(255) NOT NULL,
    email VARCHAR(254) NOT NULL,
    senha TEXT NOT NULL,
    data_cadastro TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_usuarios_nome CHECK (btrim(nome) <> ''),
    CONSTRAINT ck_usuarios_email CHECK (btrim(email) <> ''),
    CONSTRAINT ck_usuarios_senha CHECK (btrim(senha) <> '')
);

CREATE UNIQUE INDEX uk_usuarios_email ON usuarios (lower(email));

CREATE TABLE rotas (
    id UUID PRIMARY KEY,
    usuario_id UUID NOT NULL,
    nome VARCHAR(255) NOT NULL,
    identificador_original TEXT,
    latitude_origem DOUBLE PRECISION,
    longitude_origem DOUBLE PRECISION,
    distancia_estimada DOUBLE PRECISION,
    duracao_estimada DOUBLE PRECISION,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDENTE',
    data_criacao TIMESTAMP WITH TIME ZONE NOT NULL,
    data_inicio TIMESTAMP WITH TIME ZONE,
    data_conclusao TIMESTAMP WITH TIME ZONE,
    CONSTRAINT fk_rotas_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id),
    CONSTRAINT ck_rotas_nome CHECK (btrim(nome) <> ''),
    CONSTRAINT ck_rotas_status CHECK (status IN ('PENDENTE', 'EM_ANDAMENTO', 'CONCLUIDA')),
    CONSTRAINT ck_rotas_origem CHECK (
        (latitude_origem IS NULL AND longitude_origem IS NULL)
        OR (latitude_origem IS NOT NULL AND longitude_origem IS NOT NULL
            AND latitude_origem BETWEEN -90 AND 90
            AND longitude_origem BETWEEN -180 AND 180)
    ),
    CONSTRAINT ck_rotas_distancia CHECK (distancia_estimada >= 0),
    CONSTRAINT ck_rotas_duracao CHECK (duracao_estimada >= 0)
);

CREATE INDEX idx_rotas_usuario ON rotas (usuario_id);

CREATE TABLE destinos_fisicos (
    id UUID PRIMARY KEY,
    rota_id UUID NOT NULL,
    endereco_normalizado TEXT,
    logradouro TEXT,
    numero TEXT,
    complemento TEXT,
    bairro TEXT,
    cidade TEXT,
    estado TEXT,
    cep TEXT,
    latitude DOUBLE PRECISION,
    longitude DOUBLE PRECISION,
    ordem_original INTEGER,
    ordem_otimizada INTEGER,
    tempo_estimado_segundos DOUBLE PRECISION,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDENTE',
    motivo_nao_realizacao TEXT,
    CONSTRAINT fk_destinos_rota FOREIGN KEY (rota_id) REFERENCES rotas (id),
    CONSTRAINT uk_destinos_id_rota UNIQUE (id, rota_id),
    CONSTRAINT ck_destinos_status CHECK (status IN ('PENDENTE', 'CONCLUIDA', 'NAO_REALIZADA')),
    CONSTRAINT ck_destinos_coordenadas CHECK (
        (latitude IS NULL AND longitude IS NULL)
        OR (latitude IS NOT NULL AND longitude IS NOT NULL
            AND latitude BETWEEN -90 AND 90
            AND longitude BETWEEN -180 AND 180)
    ),
    CONSTRAINT ck_destinos_ordem_original CHECK (ordem_original > 0),
    CONSTRAINT ck_destinos_ordem_otimizada CHECK (ordem_otimizada > 0),
    CONSTRAINT ck_destinos_tempo CHECK (tempo_estimado_segundos >= 0),
    CONSTRAINT ck_destinos_motivo CHECK (
        status <> 'NAO_REALIZADA'
        OR (motivo_nao_realizacao IS NOT NULL AND btrim(motivo_nao_realizacao) <> '')
    )
);

CREATE INDEX idx_destinos_rota ON destinos_fisicos (rota_id);

CREATE TABLE encomendas (
    id UUID PRIMARY KEY,
    rota_id UUID NOT NULL,
    identificador_original TEXT,
    sequence_original TEXT,
    stop_original TEXT,
    codigo_rastreamento TEXT NOT NULL,
    endereco_original TEXT,
    bairro_original TEXT,
    cidade_original TEXT,
    estado_original TEXT,
    cep_original TEXT,
    latitude_original TEXT,
    longitude_original TEXT,
    destino_fisico_id UUID,
    data_importacao TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_encomendas_rota FOREIGN KEY (rota_id) REFERENCES rotas (id),
    CONSTRAINT fk_encomendas_destino_rota FOREIGN KEY (destino_fisico_id, rota_id)
        REFERENCES destinos_fisicos (id, rota_id),
    CONSTRAINT ck_encomendas_codigo CHECK (btrim(codigo_rastreamento) <> '')
);

CREATE INDEX idx_encomendas_rota ON encomendas (rota_id);
CREATE INDEX idx_encomendas_destino_rota ON encomendas (destino_fisico_id, rota_id);
