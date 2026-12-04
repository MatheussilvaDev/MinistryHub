package com.mathdev.ministryhub.ministeriado.infra;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.ministeriado.domain.MinisteriadoFuncao;
import com.mathdev.ministryhub.ministeriado.domain.StatusMinisteriado;
import com.mathdev.ministryhub.ministeriado.domain.TipoMinisteriado;

/**
 * Filtros da listagem de ministeriados, montados com a Criteria API. Cada filtro só entra se
 * vier preenchido; todos se combinam com "e". O filtro do ministério (tenant) o Hibernate já
 * acrescenta sozinho, inclusive na subconsulta.
 */
public final class MinisteriadoEspecificacoes {

    private MinisteriadoEspecificacoes() {
    }

    /**
     * @param funcaoId só quem tem esta função
     * @param tipo só quem é deste tipo em alguma função; com {@code funcaoId}, naquela função
     * @param nome trecho do nome, sem diferenciar maiúsculas nem acentos
     */
    public static Specification<Ministeriado> filtradoPor(
            @Nullable Long funcaoId,
            @Nullable StatusMinisteriado status,
            @Nullable TipoMinisteriado tipo,
            @Nullable String nome) {

        Specification<Ministeriado> especificacao = Specification.unrestricted();
        if (status != null) {
            especificacao = especificacao.and(comStatus(status));
        }
        if (funcaoId != null || tipo != null) {
            especificacao = especificacao.and(comFuncao(funcaoId, tipo));
        }
        if (nome != null && !nome.isBlank()) {
            especificacao = especificacao.and(comNome(nome.strip()));
        }
        return especificacao;
    }

    private static Specification<Ministeriado> comStatus(StatusMinisteriado status) {
        return (ministeriado, consulta, cb) -> cb.equal(ministeriado.get("status"), status);
    }

    /**
     * {@code exists} numa subconsulta, e não {@code join}: com {@code join}, quem tem duas
     * funções que casam com o filtro apareceria duas vezes na página.
     */
    private static Specification<Ministeriado> comFuncao(@Nullable Long funcaoId, @Nullable TipoMinisteriado tipo) {
        return (ministeriado, consulta, cb) -> {
            Subquery<Long> subconsulta = consulta.subquery(Long.class);
            Root<MinisteriadoFuncao> vinculo = subconsulta.from(MinisteriadoFuncao.class);

            List<Predicate> condicoes = new ArrayList<>();
            condicoes.add(cb.equal(vinculo.get("ministeriado"), ministeriado));
            if (funcaoId != null) {
                condicoes.add(cb.equal(vinculo.get("funcao").get("id"), funcaoId));
            }
            if (tipo != null) {
                condicoes.add(cb.equal(vinculo.get("tipoMinisteriado"), tipo));
            }
            subconsulta.select(vinculo.get("id")).where(condicoes.toArray(Predicate[]::new));
            return cb.exists(subconsulta);
        };
    }

    /**
     * {@code unaccent(lower(nome)) like unaccent(lower('%trecho%'))}, com a extensão
     * {@code unaccent} criada na etapa 1. Assim {@code "joao"} encontra "João".
     * {@code %} e {@code _} digitados pelo usuário são escapados e valem como texto.
     */
    private static Specification<Ministeriado> comNome(String trecho) {
        return (ministeriado, consulta, cb) -> {
            Expression<String> nome = cb.lower(ministeriado.get("pessoa").get("nome"));
            String padrao = "%" + escaparLike(trecho.toLowerCase(Locale.ROOT)) + "%";
            return cb.like(
                    cb.function("unaccent", String.class, nome),
                    cb.function("unaccent", String.class, cb.literal(padrao)),
                    '\\');
        };
    }

    private static String escaparLike(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
