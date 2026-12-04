package com.mathdev.ministryhub.funcao.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.funcao.domain.TipoFuncao;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Corpo de {@code POST /funcoes} e {@code PUT /funcoes/{id}}. Não tem {@code ministerioId}:
 * o ministério vem do cabeçalho. Um {@code tipo} fora do enum vira 400 na leitura do JSON.
 *
 * <p>O construtor compacto tira os espaços das pontas antes da validação, para que
 * {@code " a "} seja recusado como curto demais com 400, igual ao que a entidade exige.
 */
public record SalvarFuncaoRequest(
        @Schema(description = "Único no ministério, sem diferenciar maiúsculas.", example = "Flauta")
        @NotBlank(message = "Nome é obrigatório.")
        @Size(min = Funcao.NOME_MIN, max = Funcao.NOME_MAX,
                message = "Nome deve ter entre {min} e {max} caracteres.")
        String nome,

        @Schema(example = "INSTRUMENTO")
        @NotNull(message = "Tipo é obrigatório.")
        TipoFuncao tipo) {

    public SalvarFuncaoRequest {
        nome = nome == null ? null : nome.strip();
    }
}
