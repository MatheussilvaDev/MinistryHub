-- Etapa 4: funções (vozes, instrumentos e outras), por ministério.
-- O nome é único dentro do ministério sem diferenciar maiúsculas: o índice usa lower(nome),
-- e a aplicação grava o nome já sem espaços nas pontas. O mesmo nome pode existir em outro ministério.
-- A FK com ON DELETE RESTRICT é explícita: ministério não é excluído, só inativado.
CREATE TABLE funcao (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ministerio_id bigint      NOT NULL,
    nome          varchar(60) NOT NULL,
    tipo          varchar(20) NOT NULL,
    ativa         boolean     NOT NULL,
    criado_em     timestamptz NOT NULL,
    atualizado_em timestamptz NOT NULL,
    CONSTRAINT fk_funcao_ministerio FOREIGN KEY (ministerio_id) REFERENCES ministerio (id) ON DELETE RESTRICT,
    CONSTRAINT ck_funcao_tipo CHECK (tipo IN ('VOZ', 'INSTRUMENTO', 'OUTRO'))
);

-- Também atende as consultas por ministério (ministerio_id é a primeira coluna).
CREATE UNIQUE INDEX uk_funcao_ministerio_nome ON funcao (ministerio_id, lower(nome));
