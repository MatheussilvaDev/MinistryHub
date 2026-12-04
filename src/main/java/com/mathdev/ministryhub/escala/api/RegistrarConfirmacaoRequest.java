package com.mathdev.ministryhub.escala.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.escala.domain.Confirmacao;
import com.mathdev.ministryhub.escala.domain.EscalaIntegrante;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Corpo de {@code PATCH /escalas/{id}/integrantes/{integranteId}/confirmacao}. O motivo só é
 * guardado na recusa; com outro status, é ignorado. Um valor fora do enum vira 400.
 */
public record RegistrarConfirmacaoRequest(
        @Schema(example = "CONFIRMADO")
        @NotNull(message = "Status é obrigatório.")
        Confirmacao status,

        @Schema(description = "Só guardado quando o status é RECUSADO.", example = "Viagem a trabalho.")
        @Size(max = EscalaIntegrante.MOTIVO_RECUSA_MAX, message = "Motivo deve ter no máximo {max} caracteres.")
        @Nullable String motivo) {
}
