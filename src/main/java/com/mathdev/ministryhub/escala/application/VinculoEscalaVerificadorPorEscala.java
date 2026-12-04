package com.mathdev.ministryhub.escala.application;

import java.util.Collection;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.escala.infra.EscalaRepository;
import com.mathdev.ministryhub.ministeriado.application.VinculoEscalaVerificador;

/**
 * Implementação real da porta {@link VinculoEscalaVerificador} da etapa 5: um ministeriado está
 * em escala se é integrante de qualquer escala do ministério, de qualquer status. Rascunho
 * excluído já não existe, então não conta. O vocalista de uma música é sempre integrante da
 * escala, por isso basta olhar os integrantes.
 */
@Component
class VinculoEscalaVerificadorPorEscala implements VinculoEscalaVerificador {

    private final EscalaRepository escalas;

    VinculoEscalaVerificadorPorEscala(EscalaRepository escalas) {
        this.escalas = escalas;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Long> comEscala(Collection<Long> ministeriadoIds) {
        if (ministeriadoIds.isEmpty()) {
            return Set.of();
        }
        return escalas.ministeriadosEmEscala(ministeriadoIds);
    }
}
