package com.mathdev.ministryhub.escala.application;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.escala.infra.EscalaRepository;
import com.mathdev.ministryhub.repertorio.application.TemaUsoVerificador;

/** Implementação da porta {@link TemaUsoVerificador}: o tema aparece em alguma música de escala. */
@Component
class TemaUsoVerificadorPorEscala implements TemaUsoVerificador {

    private final EscalaRepository escalas;

    TemaUsoVerificadorPorEscala(EscalaRepository escalas) {
        this.escalas = escalas;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean emEscala(Long temaId) {
        return escalas.temaEmEscala(temaId);
    }
}
