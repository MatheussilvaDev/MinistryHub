package com.mathdev.ministryhub.repertorio.api;

import jakarta.validation.constraints.NotNull;

/** Corpo de {@code PATCH /momentos/{id}/status}. {@code Boolean} para que a ausência vire 400, e não {@code false}. */
public record AlterarStatusMomentoLiturgicoRequest(
        @NotNull(message = "Ativo é obrigatório.")
        Boolean ativo) {
}
