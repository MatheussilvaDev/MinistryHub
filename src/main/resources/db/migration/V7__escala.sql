-- Etapa 7: escala. A escala de um evento, quem serve nela (e em quais funções), a confirmação
-- de cada um e as músicas, em ordem e com o tom. Tudo por ministério. Todas as FKs são
-- ON DELETE RESTRICT: a aplicação remove os filhos antes (cascade da Escala), e a FK só barra o
-- que escapar disso.

-- Alvo da FK composta de escala_musica.momento_id, como as de musica e ministeriado.
ALTER TABLE momento_liturgico
    ADD CONSTRAINT uk_momento_liturgico_id_ministerio UNIQUE (id, ministerio_id);

CREATE TABLE escala (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ministerio_id bigint       NOT NULL,
    titulo        varchar(120) NOT NULL,
    inicio        timestamptz  NOT NULL,
    fim           timestamptz  NOT NULL,
    local         varchar(120),
    observacoes   varchar(500),
    status        varchar(20)  NOT NULL,
    criado_em     timestamptz  NOT NULL,
    atualizado_em timestamptz  NOT NULL,
    CONSTRAINT fk_escala_ministerio FOREIGN KEY (ministerio_id) REFERENCES ministerio (id) ON DELETE RESTRICT,
    -- Alvo das FKs compostas de escala_integrante e escala_musica.
    CONSTRAINT uk_escala_id_ministerio UNIQUE (id, ministerio_id),
    CONSTRAINT ck_escala_status CHECK (status IN ('RASCUNHO', 'PUBLICADA', 'CANCELADA')),
    -- As mesmas regras da API e da entidade: termina depois de começar, e dura até 24 horas.
    CONSTRAINT ck_escala_periodo CHECK (fim > inicio AND fim - inicio <= interval '24 hours')
);

-- Listagem por período (ordenada por inicio) e busca de conflitos de horário.
CREATE INDEX idx_escala_ministerio_inicio ON escala (ministerio_id, inicio);

CREATE TABLE escala_integrante (
    id                  bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ministerio_id       bigint      NOT NULL,
    escala_id           bigint      NOT NULL,
    ministeriado_id     bigint      NOT NULL,
    confirmacao         varchar(20) NOT NULL,
    confirmacao_origem  varchar(20),
    confirmacao_em      timestamptz,
    motivo_recusa       varchar(200),
    criado_em           timestamptz NOT NULL,
    atualizado_em       timestamptz NOT NULL,
    -- FKs compostas, como em ministeriado_funcao: a escala e o ministeriado são do mesmo
    -- ministério da linha, mesmo que a aplicação erre.
    CONSTRAINT fk_escala_integrante_escala FOREIGN KEY (escala_id, ministerio_id)
        REFERENCES escala (id, ministerio_id) ON DELETE RESTRICT,
    CONSTRAINT fk_escala_integrante_ministeriado FOREIGN KEY (ministeriado_id, ministerio_id)
        REFERENCES ministeriado (id, ministerio_id) ON DELETE RESTRICT,
    -- Uma pessoa aparece uma vez por escala, com uma ou mais funções.
    CONSTRAINT uk_escala_integrante UNIQUE (escala_id, ministeriado_id),
    CONSTRAINT ck_escala_integrante_confirmacao CHECK (confirmacao IN ('PENDENTE', 'CONFIRMADO', 'RECUSADO')),
    -- LINK e APP ficam reservados para a confirmação pelo próprio escalado (pós-MVP 1).
    CONSTRAINT ck_escala_integrante_origem CHECK (confirmacao_origem IN ('COORDENADOR', 'LINK', 'APP'))
);

-- "Ministeriado em escala" (exclusão do ministeriado), conflitos de horário e o filtro da
-- listagem por ministeriado.
CREATE INDEX idx_escala_integrante_ministeriado ON escala_integrante (ministeriado_id);

-- As funções de cada integrante na escala. Tabela de ligação de um @ManyToMany, como
-- musica_momento: o Hibernate grava só as duas chaves, por isso as colunas de auditoria têm
-- default e não há ministerio_id. Que a função seja do ministério da escala é garantido pela
-- aplicação, que só aceita funções do próprio ministeriado (ver ADR 0010 e o teste de isolamento).
CREATE TABLE escala_integrante_funcao (
    escala_integrante_id bigint      NOT NULL,
    funcao_id            bigint      NOT NULL,
    criado_em            timestamptz NOT NULL DEFAULT now(),
    atualizado_em        timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_escala_integrante_funcao PRIMARY KEY (escala_integrante_id, funcao_id),
    CONSTRAINT fk_escala_integrante_funcao_integrante FOREIGN KEY (escala_integrante_id)
        REFERENCES escala_integrante (id) ON DELETE RESTRICT,
    CONSTRAINT fk_escala_integrante_funcao_funcao FOREIGN KEY (funcao_id) REFERENCES funcao (id) ON DELETE RESTRICT
);

-- Exclusão de função (a FK barra função usada em escala).
CREATE INDEX idx_escala_integrante_funcao_funcao ON escala_integrante_funcao (funcao_id);

CREATE TABLE escala_musica (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ministerio_id   bigint      NOT NULL,
    escala_id       bigint      NOT NULL,
    musica_id       bigint      NOT NULL,
    ordem           integer     NOT NULL,
    momento_id      bigint,
    tom             varchar(4),
    vocalista_id    bigint,
    criado_em       timestamptz NOT NULL,
    atualizado_em   timestamptz NOT NULL,
    -- FKs compostas: escala, música, momento e vocalista são do ministério da linha. Com
    -- momento_id ou vocalista_id nulos, a FK composta não é conferida (MATCH SIMPLE), que é o
    -- que se quer para os campos opcionais.
    CONSTRAINT fk_escala_musica_escala FOREIGN KEY (escala_id, ministerio_id)
        REFERENCES escala (id, ministerio_id) ON DELETE RESTRICT,
    CONSTRAINT fk_escala_musica_musica FOREIGN KEY (musica_id, ministerio_id)
        REFERENCES musica (id, ministerio_id) ON DELETE RESTRICT,
    CONSTRAINT fk_escala_musica_momento FOREIGN KEY (momento_id, ministerio_id)
        REFERENCES momento_liturgico (id, ministerio_id) ON DELETE RESTRICT,
    CONSTRAINT fk_escala_musica_vocalista FOREIGN KEY (vocalista_id, ministerio_id)
        REFERENCES ministeriado (id, ministerio_id) ON DELETE RESTRICT,
    CONSTRAINT uk_escala_musica_ordem UNIQUE (escala_id, ordem),
    CONSTRAINT ck_escala_musica_ordem CHECK (ordem >= 1),
    -- A mesma expressão do value object Tom.
    CONSTRAINT ck_escala_musica_tom CHECK (tom ~ '^[A-G](#|b)?m?$')
);

-- "Música em escala" (exclusão da música) e o histórico de execuções.
CREATE INDEX idx_escala_musica_musica ON escala_musica (musica_id);
-- "Momento em escala" (exclusão do momento).
CREATE INDEX idx_escala_musica_momento ON escala_musica (momento_id);
