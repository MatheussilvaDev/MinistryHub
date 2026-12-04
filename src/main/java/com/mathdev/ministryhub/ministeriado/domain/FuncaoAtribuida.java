package com.mathdev.ministryhub.ministeriado.domain;

import java.util.Objects;

import com.mathdev.ministryhub.funcao.domain.Funcao;

/** Uma função pedida para o ministeriado, com o tipo dele nela. Entrada de {@link Ministeriado}. */
public record FuncaoAtribuida(Funcao funcao, TipoMinisteriado tipo) {

    public FuncaoAtribuida {
        Objects.requireNonNull(funcao, "funcao");
        Objects.requireNonNull(tipo, "tipo");
    }
}
