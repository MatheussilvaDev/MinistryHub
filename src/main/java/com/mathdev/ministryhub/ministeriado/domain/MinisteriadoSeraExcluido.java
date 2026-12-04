package com.mathdev.ministryhub.ministeriado.domain;

/**
 * Publicado logo antes de excluir um ministeriado, dentro da mesma transação, para que outros
 * módulos removam o que depende dele sem que {@code ministeriado} os conheça. Na etapa 6, o
 * {@code repertorio} remove os tons por vocalista. Uma falha no ouvinte desfaz a exclusão.
 */
public record MinisteriadoSeraExcluido(Long ministeriadoId) {
}
