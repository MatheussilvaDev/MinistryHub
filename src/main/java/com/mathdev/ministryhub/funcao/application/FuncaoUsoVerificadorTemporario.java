package com.mathdev.ministryhub.funcao.application;

import org.springframework.stereotype.Component;

/**
 * Implementação provisória: até a etapa 5 nada referencia uma função, então nenhuma está em uso.
 * Será removida quando o módulo {@code ministeriado} implementar {@link FuncaoUsoVerificador}.
 */
@Component
class FuncaoUsoVerificadorTemporario implements FuncaoUsoVerificador {

    @Override
    public boolean emUso(Long funcaoId) {
        return false;
    }
}
