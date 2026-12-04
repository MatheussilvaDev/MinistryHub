package com.mathdev.ministryhub.repertorio.api;

import java.util.Comparator;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.repertorio.application.MusicaDetalhe;
import com.mathdev.ministryhub.repertorio.domain.Tema;
import com.mathdev.ministryhub.repertorio.domain.Musica;
import com.mathdev.ministryhub.repertorio.domain.Tom;
import com.mathdev.ministryhub.repertorio.domain.TomVocalista;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A música com os temas (pela ordem do tema) e os tons por vocalista (pelo nome do
 * vocalista). O tom sai como texto, por exemplo {@code "C#m"}.
 */
public record MusicaResponse(
        Long id,
        String titulo,
        @Nullable String artista,
        @Nullable String tomOriginal,
        @Nullable String linkCifra,
        @Nullable String linkReferencia,
        @Nullable String observacoes,
        boolean ativa,
        List<TemaDaMusica> temas,
        List<TomDoVocalista> tonsVocalistas,
        @Schema(description = "false se a música está em alguma escala: nesse caso, desative-a.")
        boolean podeExcluir) {

    public record TemaDaMusica(Long id, String nome) {
    }

    public record TomDoVocalista(Long ministeriadoId, String nome, String tom) {
    }

    static MusicaResponse de(MusicaDetalhe detalhe) {
        Musica musica = detalhe.musica();
        List<TemaDaMusica> temas = musica.getTemas().stream()
                .sorted(Comparator.comparingInt(Tema::getOrdem).thenComparing(Tema::getNome))
                .map(tema -> new TemaDaMusica(tema.getId(), tema.getNome()))
                .toList();
        List<TomDoVocalista> tons = musica.getTonsVocalistas().stream()
                .map(MusicaResponse::tomDoVocalista)
                .sorted(Comparator.comparing(TomDoVocalista::nome))
                .toList();
        Tom tomOriginal = musica.getTomOriginal();
        return new MusicaResponse(
                musica.getId(),
                musica.getTitulo(),
                musica.getArtista(),
                tomOriginal == null ? null : tomOriginal.valor(),
                musica.getLinkCifra(),
                musica.getLinkReferencia(),
                musica.getObservacoes(),
                musica.isAtiva(),
                temas,
                tons,
                detalhe.podeExcluir());
    }

    private static TomDoVocalista tomDoVocalista(TomVocalista tom) {
        return new TomDoVocalista(
                tom.getMinisteriado().getId(), tom.getMinisteriado().getPessoa().getNome(), tom.getTom().valor());
    }
}
