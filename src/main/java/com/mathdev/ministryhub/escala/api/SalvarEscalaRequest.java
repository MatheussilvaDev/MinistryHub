package com.mathdev.ministryhub.escala.api;

import java.time.Duration;
import java.time.OffsetDateTime;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.escala.domain.DadosEscala;
import com.mathdev.ministryhub.escala.domain.Escala;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Corpo de {@code POST /escalas} e {@code PUT /escalas/{id}}. Datas em ISO-8601 com offset, por
 * exemplo {@code 2026-12-07T19:00:00-03:00}. Não tem {@code ministerioId}: vem do cabeçalho.
 */
public record SalvarEscalaRequest(
        @Schema(example = "Missa de domingo 19h")
        @NotBlank(message = "Título é obrigatório.")
        @Size(min = Escala.TITULO_MIN, max = Escala.TITULO_MAX,
                message = "Título deve ter entre {min} e {max} caracteres.")
        String titulo,

        @Schema(description = "ISO-8601 com offset.", example = "2026-12-13T19:00:00-03:00")
        @NotNull(message = "Início é obrigatório.")
        OffsetDateTime inicio,

        @Schema(description = "Depois do início, no máximo 24 horas depois.", example = "2026-12-13T21:00:00-03:00")
        @NotNull(message = "Fim é obrigatório.")
        OffsetDateTime fim,

        @Schema(example = "Igreja Matriz")
        @Size(max = Escala.LOCAL_MAX, message = "Local deve ter no máximo {max} caracteres.")
        @Nullable String local,

        @Schema(example = "Ensaio às 18h.")
        @Size(max = Escala.OBSERVACOES_MAX, message = "Observações devem ter no máximo {max} caracteres.")
        @Nullable String observacoes) {

    public SalvarEscalaRequest {
        titulo = titulo == null ? null : titulo.strip();
    }

    /** Sai com o nome {@code fimDepoisDoInicio}. Sem as datas, valem os {@code @NotNull}. */
    @AssertTrue(message = "O fim deve ser depois do início.")
    boolean isFimDepoisDoInicio() {
        return inicio == null || fim == null || fim.isAfter(inicio);
    }

    @AssertTrue(message = "A escala deve durar no máximo 24 horas.")
    boolean isDuracaoAte24Horas() {
        return inicio == null || fim == null || Duration.between(inicio, fim).compareTo(Escala.DURACAO_MAXIMA) <= 0;
    }

    DadosEscala paraDados() {
        return new DadosEscala(titulo, inicio, fim, local, observacoes);
    }
}
