package com.mathdev.ministryhub.ministeriado.application;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.funcao.application.FuncaoUsoVerificador;
import com.mathdev.ministryhub.ministeriado.infra.MinisteriadoRepository;

/**
 * Implementação real da porta {@link FuncaoUsoVerificador} da etapa 4: uma função está em uso
 * se algum ministeriado a tem. Substitui o {@code FuncaoUsoVerificadorTemporario}.
 *
 * <p>Fica neste módulo porque é ele que conhece {@code ministeriado_funcao}; assim
 * {@code funcao} continua sem depender de {@code ministeriado}. Quando o repertório e a escala
 * também usarem funções, cada um pode acrescentar a sua checagem aqui ou numa porta própria.
 */
@Component
class FuncaoUsoVerificadorPorMinisteriado implements FuncaoUsoVerificador {

    private final MinisteriadoRepository ministeriados;

    FuncaoUsoVerificadorPorMinisteriado(MinisteriadoRepository ministeriados) {
        this.ministeriados = ministeriados;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean emUso(Long funcaoId) {
        return ministeriados.existeComFuncao(funcaoId);
    }
}
