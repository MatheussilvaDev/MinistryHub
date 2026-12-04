package com.mathdev.ministryhub.ministerio.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.mathdev.ministryhub.ministerio.domain.Ministerio;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Corpo de {@code POST /ministerios} e {@code PUT /ministerios/{id}}: os dois só recebem o nome.
 *
 * <p>O construtor compacto tira os espaços das pontas antes da validação, para que
 * {@code " a "} seja recusado como curto demais com 400, igual ao que a entidade exige.
 */
public record SalvarMinisterioRequest(
        @Schema(description = "Nome do ministério (não precisa ser único).", example = "Ministério de Música Maranathá")
        @NotBlank(message = "Nome é obrigatório.")
        @Size(min = Ministerio.NOME_MIN, max = Ministerio.NOME_MAX,
                message = "Nome deve ter entre {min} e {max} caracteres.")
        String nome) {

    public SalvarMinisterioRequest {
        nome = nome == null ? null : nome.strip();
    }
}
