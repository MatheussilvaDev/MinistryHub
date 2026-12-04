package com.mathdev.ministryhub.escala.api;

import java.util.List;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/** Corpo de {@code POST /escalas/{id}/integrantes}. */
public record AdicionarIntegranteRequest(
        @NotNull(message = "Id do ministeriado é obrigatório.")
        Long ministeriadoId,

        @NotEmpty(message = "Informe pelo menos uma função.")
        List<@NotNull(message = "Função não pode ser nula.") Long> funcaoIds) {

    /** Sai com o nome {@code funcoesSemRepeticao}. */
    @AssertTrue(message = "A mesma função foi informada mais de uma vez.")
    boolean isFuncoesSemRepeticao() {
        return FuncoesSemRepeticao.valida(funcaoIds);
    }
}
