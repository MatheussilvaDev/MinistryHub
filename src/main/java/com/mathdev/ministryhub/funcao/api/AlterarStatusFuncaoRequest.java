package com.mathdev.ministryhub.funcao.api;

import jakarta.validation.constraints.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;

/** Corpo de {@code PATCH /funcoes/{id}/status}. {@code Boolean} para que a ausência vire 400, e não {@code false}. */
public record AlterarStatusFuncaoRequest(
        @Schema(example = "false")
        @NotNull(message = "Ativa é obrigatório.")
        Boolean ativa) {
}
