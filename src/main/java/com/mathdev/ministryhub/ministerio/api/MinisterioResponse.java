package com.mathdev.ministryhub.ministerio.api;

import java.time.Instant;

import com.mathdev.ministryhub.ministerio.domain.Ministerio;
import com.mathdev.ministryhub.ministerio.domain.StatusMinisterio;

public record MinisterioResponse(Long id, String nome, StatusMinisterio status, Instant criadoEm) {

    static MinisterioResponse de(Ministerio ministerio) {
        return new MinisterioResponse(
                ministerio.getId(), ministerio.getNome(), ministerio.getStatus(), ministerio.getCriadoEm());
    }
}
