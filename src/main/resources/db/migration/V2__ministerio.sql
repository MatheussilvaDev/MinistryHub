-- Etapa 3: ministério, o tenant da aplicação.
-- Escopo global: a tabela não tem ministerio_id. O nome não é único (dois ministérios
-- podem se chamar "Ministério de Música"), e não há exclusão: o ministério só é inativado.
CREATE TABLE ministerio (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome          varchar(120) NOT NULL,
    status        varchar(20)  NOT NULL,
    criado_em     timestamptz  NOT NULL,
    atualizado_em timestamptz  NOT NULL,
    CONSTRAINT ck_ministerio_status CHECK (status IN ('ATIVO', 'INATIVO'))
);
