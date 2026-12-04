package com.mathdev.ministryhub.escala.application;

import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.repertorio.domain.Tom;

/**
 * Uma música pedida no {@code PUT /escalas/{id}/musicas}, com os ids como chegam. O serviço
 * busca as entidades e monta a {@code MusicaEscolhida} do domínio.
 */
public record MusicaSolicitada(
        Long musicaId, @Nullable Long momentoId, @Nullable Tom tom, @Nullable Long vocalistaId) {
}
