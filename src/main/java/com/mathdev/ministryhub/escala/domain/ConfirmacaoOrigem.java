package com.mathdev.ministryhub.escala.domain;

/**
 * Quem registrou a confirmação. No MVP 1 não há login, então é sempre o {@code COORDENADOR}.
 * {@code LINK} (link por e-mail) e {@code APP} (o próprio escalado, logado) ficam reservados:
 * o banco já os aceita, para que entrem depois sem migration.
 */
public enum ConfirmacaoOrigem {

    COORDENADOR,
    LINK,
    APP
}
