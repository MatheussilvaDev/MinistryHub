-- Ajustes pós-MVP 1: "momento litúrgico" passa a se chamar "tema" (docs/specs/ajustes-mvp1.md).
-- Só troca nomes: tabelas, colunas, restrições, índices e a sequência. Nenhum dado muda; os
-- ministérios que já existem continuam com os momentos que tinham, agora como temas.

ALTER TABLE momento_liturgico RENAME TO tema;
ALTER SEQUENCE momento_liturgico_id_seq RENAME TO tema_id_seq;
ALTER INDEX momento_liturgico_pkey RENAME TO tema_pkey;
ALTER TABLE tema RENAME CONSTRAINT fk_momento_liturgico_ministerio TO fk_tema_ministerio;
ALTER TABLE tema RENAME CONSTRAINT ck_momento_liturgico_ordem TO ck_tema_ordem;
ALTER TABLE tema RENAME CONSTRAINT uk_momento_liturgico_id_ministerio TO uk_tema_id_ministerio;
ALTER INDEX uk_momento_liturgico_ministerio_nome RENAME TO uk_tema_ministerio_nome;

ALTER TABLE musica_momento RENAME TO musica_tema;
ALTER TABLE musica_tema RENAME COLUMN momento_id TO tema_id;
ALTER TABLE musica_tema RENAME CONSTRAINT pk_musica_momento TO pk_musica_tema;
ALTER TABLE musica_tema RENAME CONSTRAINT fk_musica_momento_musica TO fk_musica_tema_musica;
ALTER TABLE musica_tema RENAME CONSTRAINT fk_musica_momento_momento TO fk_musica_tema_tema;
ALTER INDEX idx_musica_momento_momento RENAME TO idx_musica_tema_tema;

ALTER TABLE escala_musica RENAME COLUMN momento_id TO tema_id;
ALTER TABLE escala_musica RENAME CONSTRAINT fk_escala_musica_momento TO fk_escala_musica_tema;
ALTER INDEX idx_escala_musica_momento RENAME TO idx_escala_musica_tema;
