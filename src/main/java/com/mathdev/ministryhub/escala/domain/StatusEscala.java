package com.mathdev.ministryhub.escala.domain;

/**
 * Ciclo de vida da escala: nasce {@code RASCUNHO}, é {@code PUBLICADA} quando está pronta e,
 * se o evento não acontecer, é {@code CANCELADA}. Só rascunho é excluído; publicada é cancelada,
 * para manter o histórico.
 */
public enum StatusEscala {

    RASCUNHO,
    PUBLICADA,
    CANCELADA
}
