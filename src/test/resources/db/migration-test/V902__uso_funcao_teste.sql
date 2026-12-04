-- Etapa 4: tabela só de teste que aponta para funcao, como ministeriado_funcao vai fazer na etapa 5.
-- Serve para provar a rede de segurança: excluir uma função referenciada esbarra na FK
-- (ON DELETE RESTRICT) e vira 409, mesmo que o FuncaoUsoVerificador diga que ela não está em uso.
CREATE TABLE uso_funcao_teste (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    funcao_id     bigint      NOT NULL,
    criado_em     timestamptz NOT NULL,
    atualizado_em timestamptz NOT NULL,
    CONSTRAINT fk_uso_funcao_teste_funcao FOREIGN KEY (funcao_id) REFERENCES funcao (id) ON DELETE RESTRICT
);
