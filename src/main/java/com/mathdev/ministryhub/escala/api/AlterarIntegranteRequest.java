package com.mathdev.ministryhub.escala.api;

import java.util.List;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;

/** Corpo de {@code PUT /escalas/{id}/integrantes/{integranteId}}: a lista inteira de funções. */
public record AlterarIntegranteRequest(
        @Schema(description = "A lista inteira, pelo menos uma.")
        @NotEmpty(message = "Informe pelo menos uma função.")
        List<@NotNull(message = "Função não pode ser nula.") Long> funcaoIds) {

    /** Sai com o nome {@code funcoesSemRepeticao}. */
    @AssertTrue(message = "A mesma função foi informada mais de uma vez.")
    boolean isFuncoesSemRepeticao() {
        return FuncoesSemRepeticao.valida(funcaoIds);
    }
}
