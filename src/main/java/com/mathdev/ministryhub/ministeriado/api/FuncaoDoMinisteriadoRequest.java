package com.mathdev.ministryhub.ministeriado.api;

import jakarta.validation.constraints.NotNull;

import com.mathdev.ministryhub.ministeriado.domain.TipoMinisteriado;

/** Uma função na lista {@code funcoes} do corpo de {@code POST} e {@code PUT /ministeriados}. */
public record FuncaoDoMinisteriadoRequest(
        @NotNull(message = "Id da função é obrigatório.")
        Long funcaoId,

        @NotNull(message = "Tipo do ministeriado na função é obrigatório.")
        TipoMinisteriado tipoMinisteriado) {
}
