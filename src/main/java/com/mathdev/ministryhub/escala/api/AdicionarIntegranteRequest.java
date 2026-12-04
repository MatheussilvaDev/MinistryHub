package com.mathdev.ministryhub.escala.api;

import java.util.List;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;

/** Corpo de {@code POST /escalas/{id}/integrantes}. */
public record AdicionarIntegranteRequest(
        @Schema(description = "Ministeriado ativo do ministério.", example = "1")
        @NotNull(message = "Id do ministeriado é obrigatório.")
        Long ministeriadoId,

        @Schema(description = "Funções ativas do próprio ministeriado, pelo menos uma.")
        @NotEmpty(message = "Informe pelo menos uma função.")
        List<@NotNull(message = "Função não pode ser nula.") Long> funcaoIds) {

    /** Sai com o nome {@code funcoesSemRepeticao}. */
    @AssertTrue(message = "A mesma função foi informada mais de uma vez.")
    boolean isFuncoesSemRepeticao() {
        return FuncoesSemRepeticao.valida(funcaoIds);
    }
}
