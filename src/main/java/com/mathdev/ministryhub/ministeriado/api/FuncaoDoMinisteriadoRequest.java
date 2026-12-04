package com.mathdev.ministryhub.ministeriado.api;

import jakarta.validation.constraints.NotNull;

import com.mathdev.ministryhub.ministeriado.domain.TipoMinisteriado;

import io.swagger.v3.oas.annotations.media.Schema;

/** Uma função na lista {@code funcoes} do corpo de {@code POST} e {@code PUT /ministeriados}. */
public record FuncaoDoMinisteriadoRequest(
        @Schema(description = "Id de uma função ativa do ministério.", example = "1")
        @NotNull(message = "Id da função é obrigatório.")
        Long funcaoId,

        @Schema(description = "SERVO, se já serve na função, ou PREPARACAO.", example = "SERVO")
        @NotNull(message = "Tipo do ministeriado na função é obrigatório.")
        TipoMinisteriado tipoMinisteriado) {
}
