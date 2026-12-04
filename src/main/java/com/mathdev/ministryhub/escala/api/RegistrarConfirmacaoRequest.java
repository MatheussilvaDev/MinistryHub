package com.mathdev.ministryhub.escala.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.escala.domain.Confirmacao;
import com.mathdev.ministryhub.escala.domain.EscalaIntegrante;

/**
 * Corpo de {@code PATCH /escalas/{id}/integrantes/{integranteId}/confirmacao}. O motivo só é
 * guardado na recusa; com outro status, é ignorado. Um valor fora do enum vira 400.
 */
public record RegistrarConfirmacaoRequest(
        @NotNull(message = "Status é obrigatório.")
        Confirmacao status,

        @Size(max = EscalaIntegrante.MOTIVO_RECUSA_MAX, message = "Motivo deve ter no máximo {max} caracteres.")
        @Nullable String motivo) {
}
