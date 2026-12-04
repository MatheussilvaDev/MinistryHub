package com.mathdev.ministryhub.ministerio.api;

import jakarta.validation.constraints.NotNull;

import com.mathdev.ministryhub.ministerio.domain.StatusMinisterio;

/** Corpo de {@code PATCH /ministerios/{id}/status}. Um valor fora do enum vira 400 na leitura do JSON. */
public record AlterarStatusMinisterioRequest(
        @NotNull(message = "Status é obrigatório.")
        StatusMinisterio status) {
}
