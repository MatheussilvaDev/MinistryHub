package com.mathdev.ministryhub.ministeriado.api;

import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.funcao.domain.TipoFuncao;
import com.mathdev.ministryhub.ministeriado.domain.MinisteriadoFuncao;
import com.mathdev.ministryhub.ministeriado.domain.TipoMinisteriado;

import io.swagger.v3.oas.annotations.media.Schema;

/** Uma função do ministeriado. {@code funcaoAtiva} avisa quando a função foi desativada depois do vínculo. */
@Schema(description = "Uma função do ministeriado. funcaoAtiva é false quando a função foi desativada "
        + "depois do vínculo.")
public record FuncaoDoMinisteriadoResponse(
        Long funcaoId, String nome, TipoFuncao tipo, boolean funcaoAtiva, TipoMinisteriado tipoMinisteriado) {

    static FuncaoDoMinisteriadoResponse de(MinisteriadoFuncao vinculo) {
        Funcao funcao = vinculo.getFuncao();
        return new FuncaoDoMinisteriadoResponse(
                funcao.getId(), funcao.getNome(), funcao.getTipo(), funcao.isAtiva(), vinculo.getTipoMinisteriado());
    }
}
