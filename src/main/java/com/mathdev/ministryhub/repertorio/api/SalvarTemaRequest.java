package com.mathdev.ministryhub.repertorio.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import com.mathdev.ministryhub.repertorio.domain.Tema;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Corpo de {@code POST /temas} e {@code PUT /temas/{id}}. Como em {@code SalvarFuncaoRequest},
 * o construtor compacto tira os espaços das pontas do nome antes da validação.
 */
public record SalvarTemaRequest(
        @Schema(description = "Único no ministério, sem diferenciar maiúsculas.", example = "Hino Mariano")
        @NotBlank(message = "Nome é obrigatório.")
        @Size(min = Tema.NOME_MIN, max = Tema.NOME_MAX,
                message = "Nome deve ter entre {min} e {max} caracteres.")
        String nome,

        @Schema(description = "Posição na lista; a listagem ordena por ela.", example = "9")
        @NotNull(message = "Ordem é obrigatória.")
        @PositiveOrZero(message = "Ordem não pode ser negativa.")
        Integer ordem) {

    public SalvarTemaRequest {
        nome = nome == null ? null : nome.strip();
    }
}
