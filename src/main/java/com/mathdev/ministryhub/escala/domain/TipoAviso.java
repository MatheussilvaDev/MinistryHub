package com.mathdev.ministryhub.escala.domain;

/** Tipos de {@link Aviso}. O cliente se baseia no tipo, e não no texto da mensagem. */
public enum TipoAviso {

    /** O ministeriado está em outra escala deste ministério no mesmo horário. */
    CONFLITO_HORARIO,
    /** A pessoa está numa escala de outro ministério no mesmo horário (sem detalhes). */
    CONFLITO_HORARIO_OUTRO_MINISTERIO,
    /** Todos os integrantes numa função estão em preparação nela. */
    FUNCAO_SO_PREPARACAO,
    INTEGRANTE_RECUSOU,
    MINISTERIADO_INATIVO
}
