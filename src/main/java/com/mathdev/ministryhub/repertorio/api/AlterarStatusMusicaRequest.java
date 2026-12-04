package com.mathdev.ministryhub.repertorio.api;

import jakarta.validation.constraints.NotNull;

/** Corpo de {@code PATCH /musicas/{id}/status}. {@code Boolean} para que a ausência vire 400, e não {@code false}. */
public record AlterarStatusMusicaRequest(
        @NotNull(message = "Ativa é obrigatório.")
        Boolean ativa) {
}
