ALTER TABLE destinos_fisicos
    ADD COLUMN necessita_revisao BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN motivo_revisao TEXT,
    ADD CONSTRAINT ck_destinos_revisao CHECK (
        (necessita_revisao AND motivo_revisao IS NOT NULL AND btrim(motivo_revisao) <> '')
        OR (NOT necessita_revisao AND motivo_revisao IS NULL)
    );
