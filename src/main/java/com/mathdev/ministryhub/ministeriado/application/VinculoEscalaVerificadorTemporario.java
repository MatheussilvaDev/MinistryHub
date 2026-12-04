package com.mathdev.ministryhub.ministeriado.application;

import java.util.Collection;
import java.util.Set;

import org.springframework.stereotype.Component;

/**
 * Implementação provisória: até a etapa 7 não há escalas, então nenhum ministeriado está em uma.
 * Será removida quando o módulo {@code escala} implementar {@link VinculoEscalaVerificador}.
 */
@Component
class VinculoEscalaVerificadorTemporario implements VinculoEscalaVerificador {

    @Override
    public Set<Long> comEscala(Collection<Long> ministeriadoIds) {
        return Set.of();
    }
}
