-- Etapa 3: com a tabela ministerio criada, a nota de teste passa a apontar para ela,
-- como toda tabela por ministério vai fazer. O teste de isolamento cria os ministérios antes.
ALTER TABLE nota_teste
    ADD CONSTRAINT fk_nota_teste_ministerio FOREIGN KEY (ministerio_id) REFERENCES ministerio (id);
