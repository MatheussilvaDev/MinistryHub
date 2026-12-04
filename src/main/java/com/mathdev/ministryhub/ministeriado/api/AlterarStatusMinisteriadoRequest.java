package com.mathdev.ministryhub.ministeriado.api;

import jakarta.validation.constraints.NotNull;

import com.mathdev.ministryhub.ministeriado.domain.StatusMinisteriado;

import io.swagger.v3.oas.annotations.media.Schema;

/** Corpo de {@code PATCH /ministeriados/{id}/status}. Um valor fora do enum vira 400 na leitura do JSON. */
public record AlterarStatusMinisteriadoRequest(
        @Schema(example = "INATIVO")
        @NotNull(message = "Status é obrigatório.")
        StatusMinisteriado status) {
}
