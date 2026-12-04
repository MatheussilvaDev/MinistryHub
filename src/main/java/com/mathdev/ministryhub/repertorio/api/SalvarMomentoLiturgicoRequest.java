package com.mathdev.ministryhub.repertorio.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import com.mathdev.ministryhub.repertorio.domain.MomentoLiturgico;

/**
 * Corpo de {@code POST /momentos} e {@code PUT /momentos/{id}}. Como em {@code SalvarFuncaoRequest},
 * o construtor compacto tira os espaços das pontas do nome antes da validação.
 */
public record SalvarMomentoLiturgicoRequest(
        @NotBlank(message = "Nome é obrigatório.")
        @Size(min = MomentoLiturgico.NOME_MIN, max = MomentoLiturgico.NOME_MAX,
                message = "Nome deve ter entre {min} e {max} caracteres.")
        String nome,

        @NotNull(message = "Ordem é obrigatória.")
        @PositiveOrZero(message = "Ordem não pode ser negativa.")
        Integer ordem) {

    public SalvarMomentoLiturgicoRequest {
        nome = nome == null ? null : nome.strip();
    }
}
