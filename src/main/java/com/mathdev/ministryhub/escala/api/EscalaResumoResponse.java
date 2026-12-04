package com.mathdev.ministryhub.escala.api;

import java.time.OffsetDateTime;

import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.escala.domain.Escala;
import com.mathdev.ministryhub.escala.domain.StatusEscala;

/**
 * Uma linha da listagem de escalas: só os dados próprios. Integrantes, músicas e avisos vêm no
 * {@code GET /escalas/{id}}; calculá-los para uma página inteira custaria consultas por linha.
 */
public record EscalaResumoResponse(
        Long id,
        String titulo,
        OffsetDateTime inicio,
        OffsetDateTime fim,
        @Nullable String local,
        StatusEscala status) {

    static EscalaResumoResponse de(Escala escala) {
        return new EscalaResumoResponse(
                escala.getId(),
                escala.getTitulo(),
                Datas.noFusoDoMinisterio(escala.getInicio()),
                Datas.noFusoDoMinisterio(escala.getFim()),
                escala.getLocal(),
                escala.getStatus());
    }
}
