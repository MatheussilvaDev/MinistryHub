package com.mathdev.ministryhub.escala.infra;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * <b>Uma das duas consultas que atravessam ministérios</b> (a outra é
 * {@code PessoaRepository.contarMinisteriados}; ver ADR 0002 e ADR 0010): quais pessoas, entre
 * as informadas, estão numa escala de <b>outro</b> ministério no mesmo horário.
 *
 * <p>Serve ao aviso {@code CONFLITO_HORARIO_OUTRO_MINISTERIO}. Para não revelar nada do outro
 * ministério, a resposta é só um sim ou não por pessoa: devolve o subconjunto dos ids recebidos,
 * nunca um id de escala, título, horário ou ministério. O teste
 * {@code ConflitoHorarioEntreMinisteriosConsultaTest} confere isso.
 *
 * <p>SQL nativo com {@link JdbcClient} de propósito: uma consulta JPA em {@code Escala} seria
 * filtrada pelo ministério da requisição e nunca enxergaria os outros. O filtro do próprio
 * ministério fica explícito ({@code e.ministerio_id <> :ministerioId}). Roda na conexão da
 * transação em andamento.
 */
@Component
public class ConflitoHorarioEntreMinisteriosConsulta {

    private final JdbcClient jdbc;

    ConflitoHorarioEntreMinisteriosConsulta(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @param ministerioId o ministério da escala que está sendo vista, que fica de fora
     * @param pessoaIds as pessoas dos integrantes da escala
     * @return as pessoas, entre {@code pessoaIds}, que têm escala não cancelada em outro
     *         ministério sobrepondo o período
     */
    public Set<Long> pessoasComConflito(
            Long ministerioId, Collection<Long> pessoaIds, OffsetDateTime inicio, OffsetDateTime fim) {
        if (pessoaIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(jdbc.sql("""
                        select distinct m.pessoa_id
                        from escala_integrante i
                        join escala e on e.id = i.escala_id
                        join ministeriado m on m.id = i.ministeriado_id
                        where m.pessoa_id in (:pessoaIds)
                          and e.ministerio_id <> :ministerioId
                          and e.status <> 'CANCELADA'
                          and e.inicio < :fim
                          and e.fim > :inicio
                        """)
                .param("pessoaIds", pessoaIds)
                .param("ministerioId", ministerioId)
                .param("inicio", inicio)
                .param("fim", fim)
                .query(Long.class)
                .list());
    }
}
