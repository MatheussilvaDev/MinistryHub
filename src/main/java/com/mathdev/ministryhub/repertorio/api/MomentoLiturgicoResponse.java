package com.mathdev.ministryhub.repertorio.api;

import com.mathdev.ministryhub.repertorio.domain.MomentoLiturgico;

public record MomentoLiturgicoResponse(Long id, String nome, int ordem, boolean ativo) {

    static MomentoLiturgicoResponse de(MomentoLiturgico momento) {
        return new MomentoLiturgicoResponse(momento.getId(), momento.getNome(), momento.getOrdem(), momento.isAtivo());
    }
}
