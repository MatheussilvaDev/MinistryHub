-- Etapa 5: ministeriado (o vínculo de uma pessoa com um ministério) e as funções dele.
-- As duas tabelas são por ministério. Todas as FKs são ON DELETE RESTRICT: a aplicação
-- remove os filhos antes, e a FK só barra o que escapar disso.

-- Permite que outras tabelas apontem para (id, ministerio_id) de funcao. O id sozinho já é
-- único; o par existe para a FK composta de ministeriado_funcao abaixo.
ALTER TABLE funcao
    ADD CONSTRAINT uk_funcao_id_ministerio UNIQUE (id, ministerio_id);

CREATE TABLE ministeriado (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ministerio_id bigint       NOT NULL,
    pessoa_id     bigint       NOT NULL,
    status        varchar(20)  NOT NULL,
    data_entrada  date         NOT NULL,
    observacoes   varchar(500),
    criado_em     timestamptz  NOT NULL,
    atualizado_em timestamptz  NOT NULL,
    CONSTRAINT fk_ministeriado_ministerio FOREIGN KEY (ministerio_id) REFERENCES ministerio (id) ON DELETE RESTRICT,
    CONSTRAINT fk_ministeriado_pessoa FOREIGN KEY (pessoa_id) REFERENCES pessoa (id) ON DELETE RESTRICT,
    -- Uma pessoa é ministeriado uma vez só em cada ministério. Também atende as consultas
    -- por ministério (ministerio_id é a primeira coluna).
    CONSTRAINT uk_ministeriado_ministerio_pessoa UNIQUE (ministerio_id, pessoa_id),
    -- Alvo da FK composta de ministeriado_funcao.
    CONSTRAINT uk_ministeriado_id_ministerio UNIQUE (id, ministerio_id),
    CONSTRAINT ck_ministeriado_status CHECK (status IN ('ATIVO', 'INATIVO'))
);

-- Contagem de vínculos de uma pessoa (edição dos dados pessoais e exclusão).
CREATE INDEX idx_ministeriado_pessoa ON ministeriado (pessoa_id);

CREATE TABLE ministeriado_funcao (
    id                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ministerio_id     bigint      NOT NULL,
    ministeriado_id   bigint      NOT NULL,
    funcao_id         bigint      NOT NULL,
    tipo_ministeriado varchar(20) NOT NULL,
    criado_em         timestamptz NOT NULL,
    atualizado_em     timestamptz NOT NULL,
    -- As FKs compostas garantem no banco que o ministeriado e a função são do mesmo
    -- ministério da linha: um vínculo entre ministérios diferentes é impossível, mesmo
    -- que a aplicação erre.
    CONSTRAINT fk_ministeriado_funcao_ministeriado FOREIGN KEY (ministeriado_id, ministerio_id)
        REFERENCES ministeriado (id, ministerio_id) ON DELETE RESTRICT,
    CONSTRAINT fk_ministeriado_funcao_funcao FOREIGN KEY (funcao_id, ministerio_id)
        REFERENCES funcao (id, ministerio_id) ON DELETE RESTRICT,
    CONSTRAINT uk_ministeriado_funcao UNIQUE (ministeriado_id, funcao_id),
    CONSTRAINT ck_ministeriado_funcao_tipo CHECK (tipo_ministeriado IN ('SERVO', 'PREPARACAO'))
);

-- Verificação de "função em uso" (DELETE /funcoes/{id}) e filtro da listagem por função.
CREATE INDEX idx_ministeriado_funcao_funcao ON ministeriado_funcao (funcao_id);
