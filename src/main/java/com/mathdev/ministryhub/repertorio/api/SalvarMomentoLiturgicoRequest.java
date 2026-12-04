package com.mathdev.ministryhub.repertorio.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import com.mathdev.ministryhub.repertorio.domain.MomentoLiturgico;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Corpo de {@code POST /momentos} e {@code PUT /momentos/{id}}. Como em {@code SalvarFuncaoRequest},
 * o construtor compacto tira os espaços das pontas do nome antes da validação.
 */
public record SalvarMomentoLiturgicoRequest(
        @Schema(description = "Único no ministério, sem diferenciar maiúsculas.", example = "Hino Mariano")
        @NotBlank(message = "Nome é obrigatório.")
        @Size(min = MomentoLiturgico.NOME_MIN, max = MomentoLiturgico.NOME_MAX,
                message = "Nome deve ter entre {min} e {max} caracteres.")
        String nome,

        @Schema(description = "Posição na celebração; a listagem ordena por ela.", example = "14")
        @NotNull(message = "Ordem é obrigatória.")
        @PositiveOrZero(message = "Ordem não pode ser negativa.")
        Integer ordem) {

    public SalvarMomentoLiturgicoRequest {
        nome = nome == null ? null : nome.strip();
    }
}
