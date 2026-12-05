package com.mathdev.ministryhub.repertorio.api;

import com.mathdev.ministryhub.repertorio.domain.Tema;

public record TemaResponse(Long id, String nome, int ordem, boolean ativo) {

    static TemaResponse de(Tema tema) {
        return new TemaResponse(tema.getId(), tema.getNome(), tema.getOrdem(), tema.isAtivo());
    }
}
