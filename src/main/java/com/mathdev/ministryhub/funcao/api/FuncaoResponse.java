package com.mathdev.ministryhub.funcao.api;

import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.funcao.domain.TipoFuncao;

public record FuncaoResponse(Long id, String nome, TipoFuncao tipo, boolean ativa) {

    static FuncaoResponse de(Funcao funcao) {
        return new FuncaoResponse(funcao.getId(), funcao.getNome(), funcao.getTipo(), funcao.isAtiva());
    }
}
