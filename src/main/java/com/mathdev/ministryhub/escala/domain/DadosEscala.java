package com.mathdev.ministryhub.escala.domain;

import java.time.OffsetDateTime;

import org.jspecify.annotations.Nullable;

/**
 * Os campos próprios da escala, como chegam no cadastro e na edição. Integrantes e músicas
 * mudam por métodos próprios da {@link Escala}. Quem valida e limpa os valores é a escala.
 */
public record DadosEscala(
        String titulo,
        OffsetDateTime inicio,
        OffsetDateTime fim,
        @Nullable String local,
        @Nullable String observacoes) {
}
