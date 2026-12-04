package com.mathdev.ministryhub.escala.domain;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Um aviso para o coordenador sobre a escala. Não bloqueia nada: é calculado na hora, a cada
 * leitura, e nunca gravado (ver {@link AvisosDaEscala}).
 *
 * @param ministeriadoId a quem o aviso se refere, quando é sobre um integrante
 * @param funcaoId a função, no aviso de função só com quem está em preparação
 * @param escalaId a outra escala, no conflito de horário <b>do mesmo ministério</b>
 */
public record Aviso(
        TipoAviso tipo,
        String mensagem,
        @Nullable Long ministeriadoId,
        @Nullable Long funcaoId,
        @Nullable Long escalaId) {

    public Aviso {
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(mensagem, "mensagem");
    }
}
