package com.mathdev.ministryhub.escala.api;

import java.time.OffsetDateTime;

import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.escala.domain.Escala;
import com.mathdev.ministryhub.escala.domain.EscalaMusica;
import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.repertorio.domain.MomentoLiturgico;
import com.mathdev.ministryhub.repertorio.domain.Tom;

/** Uma vez em que a música foi tocada: a escala, o momento, o tom e quem cantou. */
public record ExecucaoMusicaResponse(
        Long escalaId,
        String titulo,
        OffsetDateTime inicio,
        int ordem,
        @Nullable String momento,
        @Nullable String tom,
        @Nullable String vocalista) {

    static ExecucaoMusicaResponse de(EscalaMusica item) {
        Escala escala = item.getEscala();
        MomentoLiturgico momento = item.getMomento();
        Tom tom = item.getTom();
        Ministeriado vocalista = item.getVocalista();
        return new ExecucaoMusicaResponse(
                escala.getId(),
                escala.getTitulo(),
                Datas.noFusoDoMinisterio(escala.getInicio()),
                item.getOrdem(),
                momento == null ? null : momento.getNome(),
                tom == null ? null : tom.valor(),
                vocalista == null ? null : vocalista.getPessoa().getNome());
    }
}
