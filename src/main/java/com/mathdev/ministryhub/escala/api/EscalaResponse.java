package com.mathdev.ministryhub.escala.api;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.escala.application.EscalaDetalhe;
import com.mathdev.ministryhub.escala.domain.Aviso;
import com.mathdev.ministryhub.escala.domain.Confirmacao;
import com.mathdev.ministryhub.escala.domain.ConfirmacaoOrigem;
import com.mathdev.ministryhub.escala.domain.Escala;
import com.mathdev.ministryhub.escala.domain.EscalaIntegrante;
import com.mathdev.ministryhub.escala.domain.EscalaMusica;
import com.mathdev.ministryhub.escala.domain.StatusEscala;
import com.mathdev.ministryhub.escala.domain.TipoAviso;
import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.funcao.domain.TipoFuncao;
import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.ministeriado.domain.TipoMinisteriado;
import com.mathdev.ministryhub.repertorio.domain.MomentoLiturgico;
import com.mathdev.ministryhub.repertorio.domain.Musica;
import com.mathdev.ministryhub.repertorio.domain.Tom;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A escala inteira: integrantes (pelo nome), músicas (pela ordem) e avisos. {@code realizada}
 * diz se o evento já terminou (e a escala só aceita confirmação e observações).
 */
public record EscalaResponse(
        Long id,
        String titulo,
        OffsetDateTime inicio,
        OffsetDateTime fim,
        @Nullable String local,
        @Nullable String observacoes,
        StatusEscala status,
        @Schema(description = "true quando o fim já passou: a escala só aceita confirmação e observações.")
        boolean realizada,
        List<Integrante> integrantes,
        List<MusicaDaEscala> musicas,
        @Schema(description = "Calculados na hora; não impedem nada.")
        List<AvisoDaEscala> avisos) {

    /**
     * @param ativo se o ministeriado está ativo no ministério (inativo continua na escala, com aviso)
     */
    public record Integrante(
            Long id,
            Long ministeriadoId,
            String nome,
            @Schema(description = "false se o ministeriado foi inativado depois de escalado (gera aviso).")
            boolean ativo,
            List<FuncaoDoIntegrante> funcoes,
            Confirmacao confirmacao,
            @Schema(description = "Quem registrou a confirmação. No MVP 1, sempre COORDENADOR.")
            @Nullable ConfirmacaoOrigem confirmacaoOrigem,
            @Nullable Instant confirmacaoEm,
            @Nullable String motivoRecusa) {
    }

    /**
     * @param tipoMinisteriado o tipo atual do ministeriado na função; {@code null} se ele não tem
     *        mais a função
     */
    public record FuncaoDoIntegrante(
            Long id,
            String nome,
            TipoFuncao tipo,
            @Schema(description = "O tipo atual do ministeriado na função; null se ele não tem mais a função.")
            @Nullable TipoMinisteriado tipoMinisteriado) {
    }

    public record MusicaDaEscala(
            int ordem,
            Long musicaId,
            String titulo,
            @Nullable String artista,
            @Nullable Long momentoId,
            @Nullable String momento,
            @Schema(description = "O tom em que a música será tocada, já resolvido.")
            @Nullable String tom,
            @Nullable Long vocalistaId,
            @Nullable String vocalista,
            @Nullable String linkCifra,
            @Nullable String linkReferencia) {
    }

    @Schema(description = "Avisos não bloqueiam: o coordenador decide o que fazer.")
    public record AvisoDaEscala(
            TipoAviso tipo,
            String mensagem,
            @Nullable Long ministeriadoId,
            @Nullable Long funcaoId,
            @Schema(description = "A outra escala do mesmo ministério, no aviso de conflito de horário. "
                    + "Conflito em outro ministério não traz nada além da mensagem.")
            @Nullable Long escalaId) {
    }

    static EscalaResponse de(EscalaDetalhe detalhe) {
        Escala escala = detalhe.escala();
        List<Integrante> integrantes = escala.getIntegrantes().stream()
                .map(EscalaResponse::integrante)
                .sorted(Comparator.comparing(Integrante::nome).thenComparing(Integrante::id))
                .toList();
        List<MusicaDaEscala> musicas = escala.getMusicas().stream()
                .map(EscalaResponse::musica)
                .toList();
        List<AvisoDaEscala> avisos = detalhe.avisos().stream()
                .map(EscalaResponse::aviso)
                .toList();
        return new EscalaResponse(
                escala.getId(),
                escala.getTitulo(),
                Datas.noFusoDoMinisterio(escala.getInicio()),
                Datas.noFusoDoMinisterio(escala.getFim()),
                escala.getLocal(),
                escala.getObservacoes(),
                escala.getStatus(),
                detalhe.realizada(),
                integrantes,
                musicas,
                avisos);
    }

    private static Integrante integrante(EscalaIntegrante integrante) {
        Ministeriado ministeriado = integrante.getMinisteriado();
        List<FuncaoDoIntegrante> funcoes = integrante.getFuncoes().stream()
                .sorted(Comparator.comparing(Funcao::getNome))
                .map(funcao -> new FuncaoDoIntegrante(funcao.getId(), funcao.getNome(), funcao.getTipo(),
                        ministeriado.tipoNaFuncao(funcao).orElse(null)))
                .toList();
        return new Integrante(
                integrante.getId(),
                ministeriado.getId(),
                ministeriado.getPessoa().getNome(),
                ministeriado.isAtivo(),
                funcoes,
                integrante.getConfirmacao(),
                integrante.getConfirmacaoOrigem(),
                integrante.getConfirmacaoEm(),
                integrante.getMotivoRecusa());
    }

    private static MusicaDaEscala musica(EscalaMusica item) {
        Musica musica = item.getMusica();
        MomentoLiturgico momento = item.getMomento();
        Tom tom = item.getTom();
        Ministeriado vocalista = item.getVocalista();
        return new MusicaDaEscala(
                item.getOrdem(),
                musica.getId(),
                musica.getTitulo(),
                musica.getArtista(),
                momento == null ? null : momento.getId(),
                momento == null ? null : momento.getNome(),
                tom == null ? null : tom.valor(),
                vocalista == null ? null : vocalista.getId(),
                vocalista == null ? null : vocalista.getPessoa().getNome(),
                musica.getLinkCifra(),
                musica.getLinkReferencia());
    }

    private static AvisoDaEscala aviso(Aviso aviso) {
        return new AvisoDaEscala(aviso.tipo(), aviso.mensagem(), aviso.ministeriadoId(), aviso.funcaoId(), aviso.escalaId());
    }
}
