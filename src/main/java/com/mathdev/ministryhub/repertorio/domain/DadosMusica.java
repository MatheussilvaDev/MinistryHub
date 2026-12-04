package com.mathdev.ministryhub.repertorio.domain;

import org.jspecify.annotations.Nullable;

/**
 * Os campos próprios da música, como chegam no cadastro e na edição. Os momentos ficam de fora
 * porque são entidades, buscadas pelo serviço. Quem valida e limpa os valores é a {@link Musica}.
 */
public record DadosMusica(
        String titulo,
        @Nullable String artista,
        @Nullable Tom tomOriginal,
        @Nullable String linkCifra,
        @Nullable String linkReferencia,
        @Nullable String observacoes) {
}
