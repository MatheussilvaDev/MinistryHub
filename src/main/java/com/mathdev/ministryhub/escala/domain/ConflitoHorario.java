package com.mathdev.ministryhub.escala.domain;

import java.time.OffsetDateTime;

/**
 * O ministeriado também está noutra escala do mesmo ministério, que se sobrepõe a esta. Montado
 * direto pela consulta do repositório ({@code select new}).
 */
public record ConflitoHorario(Long ministeriadoId, Long escalaId, String titulo, OffsetDateTime inicio) {
}
