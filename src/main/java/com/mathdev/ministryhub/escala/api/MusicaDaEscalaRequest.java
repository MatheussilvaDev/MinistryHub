package com.mathdev.ministryhub.escala.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.escala.application.MusicaSolicitada;
import com.mathdev.ministryhub.repertorio.domain.Tom;

/**
 * Um item do corpo de {@code PUT /escalas/{id}/musicas}, que é uma lista. A posição na lista é a
 * ordem da música. Sem {@code tom}, vale o do vocalista e, sem ele, o original. O tom é
 * normalizado antes da validação, como em {@code DefinirTomVocalistaRequest}; em branco conta
 * como não informado.
 */
public record MusicaDaEscalaRequest(
        @NotNull(message = "Id da música é obrigatório.")
        Long musicaId,

        @Nullable Long momentoId,

        @Pattern(regexp = Tom.PADRAO, message = "Tom inválido. Use a nota de A a G, com # ou b e m para menor (ex.: C#m).")
        @Nullable String tom,

        @Nullable Long vocalistaId) {

    public MusicaDaEscalaRequest {
        tom = tom == null || tom.isBlank() ? null : Tom.normalizar(tom);
    }

    MusicaSolicitada paraSolicitada() {
        return new MusicaSolicitada(musicaId, momentoId, tom == null ? null : Tom.de(tom), vocalistaId);
    }
}
