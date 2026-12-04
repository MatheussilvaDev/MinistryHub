package com.mathdev.ministryhub.repertorio.application;

import java.util.Collection;
import java.util.Set;

import org.springframework.stereotype.Component;

/**
 * Implementação provisória: até a etapa 7 não há escalas, então nenhuma música está em uma.
 * Será removida quando o módulo {@code escala} implementar {@link MusicaUsoVerificador}.
 */
@Component
class MusicaUsoVerificadorTemporario implements MusicaUsoVerificador {

    @Override
    public Set<Long> emEscala(Collection<Long> musicaIds) {
        return Set.of();
    }
}
