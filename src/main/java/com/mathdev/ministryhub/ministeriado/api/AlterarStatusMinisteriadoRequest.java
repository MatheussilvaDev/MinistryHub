package com.mathdev.ministryhub.ministeriado.api;

import jakarta.validation.constraints.NotNull;

import com.mathdev.ministryhub.ministeriado.domain.StatusMinisteriado;

/** Corpo de {@code PATCH /ministeriados/{id}/status}. Um valor fora do enum vira 400 na leitura do JSON. */
public record AlterarStatusMinisteriadoRequest(
        @NotNull(message = "Status é obrigatório.")
        StatusMinisteriado status) {
}
