package com.mathdev.ministryhub.escala.application;

import java.util.Collection;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.escala.infra.EscalaRepository;
import com.mathdev.ministryhub.repertorio.application.MusicaUsoVerificador;

/**
 * Implementação real da porta {@link MusicaUsoVerificador} da etapa 6: uma música está em uso se
 * aparece em qualquer escala do ministério, de qualquer status.
 */
@Component
class MusicaUsoVerificadorPorEscala implements MusicaUsoVerificador {

    private final EscalaRepository escalas;

    MusicaUsoVerificadorPorEscala(EscalaRepository escalas) {
        this.escalas = escalas;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Long> emEscala(Collection<Long> musicaIds) {
        if (musicaIds.isEmpty()) {
            return Set.of();
        }
        return escalas.musicasEmEscala(musicaIds);
    }
}
