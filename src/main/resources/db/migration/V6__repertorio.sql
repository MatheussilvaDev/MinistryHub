-- Etapa 6: repertório. Momentos litúrgicos, músicas, os momentos de cada música e o tom de
-- cada vocalista. Tudo por ministério. A letra da música não é guardada, só links (ADR 0009).
-- Todas as FKs são ON DELETE RESTRICT: a aplicação remove os filhos antes, e a FK só barra o
-- que escapar disso.

-- unaccent() não pode entrar num índice, porque não é IMMUTABLE (depende do dicionário, que
-- poderia mudar). Esta função fixa o dicionário pelo nome qualificado e se declara IMMUTABLE,
-- o que permite o índice único de música abaixo. A busca de músicas usa a mesma função.
CREATE FUNCTION sem_acento(texto text) RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT
    AS $$ SELECT public.unaccent('public.unaccent'::regdictionary, texto) $$;

CREATE TABLE momento_liturgico (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ministerio_id bigint      NOT NULL,
    nome          varchar(60) NOT NULL,
    ordem         integer     NOT NULL,
    ativo         boolean     NOT NULL,
    criado_em     timestamptz NOT NULL,
    atualizado_em timestamptz NOT NULL,
    CONSTRAINT fk_momento_liturgico_ministerio FOREIGN KEY (ministerio_id) REFERENCES ministerio (id) ON DELETE RESTRICT,
    CONSTRAINT ck_momento_liturgico_ordem CHECK (ordem >= 0)
);

-- Nome único no ministério sem diferenciar maiúsculas, como em funcao.
CREATE UNIQUE INDEX uk_momento_liturgico_ministerio_nome ON momento_liturgico (ministerio_id, lower(nome));

CREATE TABLE musica (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ministerio_id   bigint       NOT NULL,
    titulo          varchar(150) NOT NULL,
    artista         varchar(120),
    tom_original    varchar(4),
    link_cifra      varchar(500),
    link_referencia varchar(500),
    observacoes     varchar(500),
    ativa           boolean      NOT NULL,
    criado_em       timestamptz  NOT NULL,
    atualizado_em   timestamptz  NOT NULL,
    CONSTRAINT fk_musica_ministerio FOREIGN KEY (ministerio_id) REFERENCES ministerio (id) ON DELETE RESTRICT,
    -- Alvo da FK composta de tom_vocalista.
    CONSTRAINT uk_musica_id_ministerio UNIQUE (id, ministerio_id),
    -- A mesma expressão do value object Tom.
    CONSTRAINT ck_musica_tom_original CHECK (tom_original ~ '^[A-G](#|b)?m?$')
);

-- A mesma música (título + artista, sem diferenciar maiúsculas e acentos) não se repete no
-- ministério. Sem artista conta como artista vazio, para que duas "Ruah" sem artista também
-- colidam (em índice único, dois NULL não colidem).
CREATE UNIQUE INDEX uk_musica_ministerio_titulo_artista
    ON musica (ministerio_id, sem_acento(lower(titulo)), sem_acento(lower(coalesce(artista, ''))));

-- Os momentos de cada música. Tabela de ligação de um @ManyToMany: o Hibernate grava só as
-- duas chaves, por isso as colunas de auditoria têm default e não há ministerio_id. Que a
-- música e o momento sejam do mesmo ministério é garantido pela aplicação, que só vincula
-- momentos buscados no ministério da requisição (ver ADR 0009 e o teste de isolamento).
CREATE TABLE musica_momento (
    musica_id     bigint      NOT NULL,
    momento_id    bigint      NOT NULL,
    criado_em     timestamptz NOT NULL DEFAULT now(),
    atualizado_em timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_musica_momento PRIMARY KEY (musica_id, momento_id),
    CONSTRAINT fk_musica_momento_musica FOREIGN KEY (musica_id) REFERENCES musica (id) ON DELETE RESTRICT,
    CONSTRAINT fk_musica_momento_momento FOREIGN KEY (momento_id) REFERENCES momento_liturgico (id) ON DELETE RESTRICT
);

-- Verificação de "momento em uso" (DELETE /momentos/{id}) e filtro da busca por momento.
CREATE INDEX idx_musica_momento_momento ON musica_momento (momento_id);

CREATE TABLE tom_vocalista (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ministerio_id   bigint      NOT NULL,
    musica_id       bigint      NOT NULL,
    ministeriado_id bigint      NOT NULL,
    tom             varchar(4)  NOT NULL,
    criado_em       timestamptz NOT NULL,
    atualizado_em   timestamptz NOT NULL,
    -- FKs compostas, como em ministeriado_funcao: a música e o vocalista são do mesmo
    -- ministério da linha, mesmo que a aplicação erre.
    CONSTRAINT fk_tom_vocalista_musica FOREIGN KEY (musica_id, ministerio_id)
        REFERENCES musica (id, ministerio_id) ON DELETE RESTRICT,
    CONSTRAINT fk_tom_vocalista_ministeriado FOREIGN KEY (ministeriado_id, ministerio_id)
        REFERENCES ministeriado (id, ministerio_id) ON DELETE RESTRICT,
    CONSTRAINT uk_tom_vocalista UNIQUE (musica_id, ministeriado_id),
    CONSTRAINT ck_tom_vocalista_tom CHECK (tom ~ '^[A-G](#|b)?m?$')
);

-- Exclusão do ministeriado remove os tons dele.
CREATE INDEX idx_tom_vocalista_ministeriado ON tom_vocalista (ministeriado_id);
