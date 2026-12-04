package com.mathdev.ministryhub.repertorio.infra;

import java.util.Locale;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

import com.mathdev.ministryhub.repertorio.domain.MomentoLiturgico;
import com.mathdev.ministryhub.repertorio.domain.Musica;

/**
 * Filtros da busca de músicas, montados com a Criteria API, como os de ministeriado. Cada
 * filtro só entra se vier preenchido; todos se combinam com "e". O filtro do ministério (tenant)
 * o Hibernate já acrescenta sozinho.
 */
public final class MusicaEspecificacoes {

    private MusicaEspecificacoes() {
    }

    /**
     * @param busca trecho do título ou do artista, sem diferenciar maiúsculas nem acentos
     * @param momentoId só as músicas com este momento
     * @param ativa só as ativas, ou só as desativadas
     */
    public static Specification<Musica> filtradoPor(@Nullable String busca, @Nullable Long momentoId, boolean ativa) {
        Specification<Musica> especificacao = (musica, consulta, cb) -> cb.equal(musica.get("ativa"), ativa);
        if (momentoId != null) {
            especificacao = especificacao.and(comMomento(momentoId));
        }
        if (busca != null && !busca.isBlank()) {
            especificacao = especificacao.and(comTrecho(busca.strip()));
        }
        return especificacao;
    }

    /**
     * {@code exists} numa subconsulta, e não {@code join} na consulta principal, pelo mesmo
     * motivo da listagem de ministeriados: manter uma linha por música na página.
     */
    private static Specification<Musica> comMomento(Long momentoId) {
        return (musica, consulta, cb) -> {
            Subquery<Long> subconsulta = consulta.subquery(Long.class);
            Root<Musica> mesma = subconsulta.from(Musica.class);
            Join<Musica, MomentoLiturgico> momento = mesma.join("momentos");
            subconsulta.select(mesma.get("id"))
                    .where(cb.equal(mesma, musica), cb.equal(momento.get("id"), momentoId));
            return cb.exists(subconsulta);
        };
    }

    /**
     * {@code sem_acento(lower(campo)) like sem_acento('%trecho%')} no título ou no artista.
     * Assim {@code "gloria"} encontra "Glória". {@code %} e {@code _} digitados pelo usuário
     * são escapados e valem como texto.
     */
    private static Specification<Musica> comTrecho(String trecho) {
        return (musica, consulta, cb) -> {
            String padrao = "%" + escaparLike(trecho.toLowerCase(Locale.ROOT)) + "%";
            Expression<String> padraoSemAcento = semAcento(cb, cb.literal(padrao));
            Expression<String> titulo = semAcento(cb, cb.lower(musica.get("titulo")));
            Expression<String> artista = semAcento(cb, cb.lower(cb.coalesce(musica.get("artista"), "")));
            return cb.or(
                    cb.like(titulo, padraoSemAcento, '\\'),
                    cb.like(artista, padraoSemAcento, '\\'));
        };
    }

    private static Expression<String> semAcento(CriteriaBuilder cb, Expression<String> texto) {
        return cb.function("sem_acento", String.class, texto);
    }

    private static String escaparLike(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
