package com.mathdev.ministryhub.escala.infra;

import java.time.OffsetDateTime;

import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

import com.mathdev.ministryhub.escala.domain.Escala;
import com.mathdev.ministryhub.escala.domain.EscalaIntegrante;
import com.mathdev.ministryhub.escala.domain.StatusEscala;

/**
 * Filtros da listagem de escalas, montados com a Criteria API, como os de ministeriado e de
 * música. Cada filtro só entra se vier preenchido; todos se combinam com "e". O filtro do
 * ministério (tenant) o Hibernate já acrescenta sozinho, inclusive na subconsulta.
 */
public final class EscalaEspecificacoes {

    private EscalaEspecificacoes() {
    }

    /**
     * @param aPartirDe só as que começam neste instante ou depois
     * @param antesDe só as que começam antes deste instante
     * @param ministeriadoId só as que têm este ministeriado como integrante
     */
    public static Specification<Escala> filtradoPor(
            OffsetDateTime aPartirDe,
            @Nullable OffsetDateTime antesDe,
            @Nullable StatusEscala status,
            @Nullable Long ministeriadoId) {

        Specification<Escala> especificacao =
                (escala, consulta, cb) -> cb.greaterThanOrEqualTo(escala.get("inicio"), aPartirDe);
        if (antesDe != null) {
            especificacao = especificacao.and((escala, consulta, cb) -> cb.lessThan(escala.get("inicio"), antesDe));
        }
        if (status != null) {
            especificacao = especificacao.and((escala, consulta, cb) -> cb.equal(escala.get("status"), status));
        }
        if (ministeriadoId != null) {
            especificacao = especificacao.and(comIntegrante(ministeriadoId));
        }
        return especificacao;
    }

    /** {@code exists} numa subconsulta, para manter uma linha por escala na página. */
    private static Specification<Escala> comIntegrante(Long ministeriadoId) {
        return (escala, consulta, cb) -> {
            Subquery<Long> subconsulta = consulta.subquery(Long.class);
            Root<EscalaIntegrante> integrante = subconsulta.from(EscalaIntegrante.class);
            subconsulta.select(integrante.get("id")).where(
                    cb.equal(integrante.get("escala"), escala),
                    cb.equal(integrante.get("ministeriado").get("id"), ministeriadoId));
            return cb.exists(subconsulta);
        };
    }
}
