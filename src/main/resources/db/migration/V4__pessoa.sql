-- Etapa 5: pessoa, global (sem ministerio_id).
-- A mesma pessoa pode ser ministeriado de vários ministérios; quem a identifica é o e-mail,
-- gravado já normalizado pela aplicação (sem espaços nas pontas, minúsculas). Por isso o
-- índice único é sobre a coluna pura, e não sobre lower(email).
-- Sem telefone nem outros dados pessoais (LGPD: só o necessário).
CREATE TABLE pessoa (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome          varchar(120) NOT NULL,
    email         varchar(254) NOT NULL,
    criado_em     timestamptz  NOT NULL,
    atualizado_em timestamptz  NOT NULL,
    CONSTRAINT uk_pessoa_email UNIQUE (email)
);
