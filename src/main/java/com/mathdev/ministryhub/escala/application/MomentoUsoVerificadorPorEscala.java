package com.mathdev.ministryhub.escala.application;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.escala.infra.EscalaRepository;
import com.mathdev.ministryhub.repertorio.application.MomentoUsoVerificador;

/** Implementação da porta {@link MomentoUsoVerificador}: o momento aparece em alguma música de escala. */
@Component
class MomentoUsoVerificadorPorEscala implements MomentoUsoVerificador {

    private final EscalaRepository escalas;

    MomentoUsoVerificadorPorEscala(EscalaRepository escalas) {
        this.escalas = escalas;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean emEscala(Long momentoId) {
        return escalas.momentoEmEscala(momentoId);
    }
}
