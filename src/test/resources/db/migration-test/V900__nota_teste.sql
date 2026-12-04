-- Tabela só de teste, usada pelo teste de isolamento da etapa 2 (multi-tenancy).
-- Fica fora de src/main e só entra no Flyway pelo perfil "test" (application-test.yml).
CREATE TABLE nota_teste (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ministerio_id bigint       NOT NULL,
    texto         varchar(200) NOT NULL,
    criado_em     timestamptz  NOT NULL,
    atualizado_em timestamptz  NOT NULL
);

CREATE INDEX idx_nota_teste_ministerio_id ON nota_teste (ministerio_id);
