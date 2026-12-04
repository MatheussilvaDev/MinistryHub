package com.mathdev.ministryhub.escala.domain;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.repertorio.domain.MomentoLiturgico;
import com.mathdev.ministryhub.repertorio.domain.Musica;
import com.mathdev.ministryhub.repertorio.domain.Tom;

/**
 * Uma música pedida para a escala, já com as entidades buscadas pelo serviço. Entrada de
 * {@link Escala#definirMusicas}.
 *
 * @param tom {@code null}: o tom do vocalista na música, senão o tom original
 * @param vocalistaId o ministeriado que canta; precisa ser integrante da escala com função de voz
 */
public record MusicaEscolhida(
        Musica musica,
        @Nullable MomentoLiturgico momento,
        @Nullable Tom tom,
        @Nullable Long vocalistaId) {

    public MusicaEscolhida {
        Objects.requireNonNull(musica, "musica");
    }
}
