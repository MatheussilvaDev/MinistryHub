package com.mathdev.ministryhub.funcao.api;

import jakarta.validation.constraints.NotNull;

/** Corpo de {@code PATCH /funcoes/{id}/status}. {@code Boolean} para que a ausência vire 400, e não {@code false}. */
public record AlterarStatusFuncaoRequest(
        @NotNull(message = "Ativa é obrigatório.")
        Boolean ativa) {
}
