package com.mathdev.ministryhub.escala.infra;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import com.mathdev.ministryhub.escala.domain.ConflitoHorario;
import com.mathdev.ministryhub.escala.domain.Escala;
import com.mathdev.ministryhub.escala.domain.EscalaIntegrante;
import com.mathdev.ministryhub.escala.domain.EscalaMusica;

/**
 * Todas as consultas já vêm filtradas pelo ministério da sessão ({@code @TenantId} em
 * {@link Escala}, {@link EscalaIntegrante} e {@link EscalaMusica}); nenhum método recebe
 * {@code ministerioId}. A única consulta que atravessa ministérios não está aqui, e sim em
 * {@link ConflitoHorarioEntreMinisteriosConsulta}.
 *
 * <p>A escala completa é carregada em três consultas ({@link #buscarComIntegrantes},
 * {@link #carregarFuncoesDosIntegrantes} e {@link #carregarMusicas}), e não numa só: buscar as
 * duas listas (integrantes e músicas) no mesmo {@code join fetch} multiplicaria as linhas, e o
 * Hibernate recusa ({@code MultipleBagFetchException}).
 */
public interface EscalaRepository extends JpaRepository<Escala, Long>, JpaSpecificationExecutor<Escala> {

    /** A escala com os integrantes, o ministeriado e a pessoa de cada um. */
    @Query("""
            select e from Escala e
            left join fetch e.integrantes i
            left join fetch i.ministeriado m
            left join fetch m.pessoa
            where e.id = :id
            """)
    Optional<Escala> buscarComIntegrantes(Long id);

    /** As funções de cada integrante nesta escala. Os integrantes já estão na sessão. */
    @Query("select i from EscalaIntegrante i left join fetch i.funcoes where i.escala.id = :escalaId")
    List<EscalaIntegrante> carregarFuncoesDosIntegrantes(Long escalaId);

    /** As músicas, com a música, o momento e o vocalista de cada uma. A escala já está na sessão. */
    @Query("""
            select e from Escala e
            left join fetch e.musicas em
            left join fetch em.musica
            left join fetch em.momento
            left join fetch em.vocalista v
            left join fetch v.pessoa
            where e.id = :id
            """)
    Optional<Escala> carregarMusicas(Long id);

    /**
     * Outras escalas deste ministério, não canceladas, em que algum dos ministeriados está e que
     * se sobrepõem ao período (começam antes do fim e terminam depois do início). Encostar não é
     * sobrepor: uma que termina às 19h não conflita com uma que começa às 19h.
     */
    @Query("""
            select new com.mathdev.ministryhub.escala.domain.ConflitoHorario(i.ministeriado.id, e.id, e.titulo, e.inicio)
            from EscalaIntegrante i join i.escala e
            where i.ministeriado.id in :ministeriadoIds
              and e.id <> :escalaId
              and e.status <> com.mathdev.ministryhub.escala.domain.StatusEscala.CANCELADA
              and e.inicio < :fim
              and e.fim > :inicio
            """)
    List<ConflitoHorario> conflitosDeHorario(
            Collection<Long> ministeriadoIds, Long escalaId, OffsetDateTime inicio, OffsetDateTime fim);

    /** Os ids, entre os informados, de ministeriados que estão em alguma escala deste ministério. */
    @Query("select distinct i.ministeriado.id from EscalaIntegrante i where i.ministeriado.id in :ids")
    Set<Long> ministeriadosEmEscala(Collection<Long> ids);

    /** Os ids, entre os informados, de músicas que estão em alguma escala deste ministério. */
    @Query("select distinct em.musica.id from EscalaMusica em where em.musica.id in :ids")
    Set<Long> musicasEmEscala(Collection<Long> ids);

    @Query("select count(em) > 0 from EscalaMusica em where em.momento.id = :momentoId")
    boolean momentoEmEscala(Long momentoId);

    /**
     * Histórico da música: as vezes em que ela foi tocada em escala publicada que já terminou, da
     * mais recente para a mais antiga. A contagem é escrita à parte porque a consulta principal
     * tem {@code join fetch}, que não cabe num {@code count}.
     */
    @Query(value = """
            select em from EscalaMusica em
            join fetch em.escala e
            left join fetch em.momento
            left join fetch em.vocalista v
            left join fetch v.pessoa
            where em.musica.id = :musicaId
              and e.status = com.mathdev.ministryhub.escala.domain.StatusEscala.PUBLICADA
              and e.fim <= :agora
            order by e.inicio desc, em.ordem
            """,
            countQuery = """
            select count(em) from EscalaMusica em join em.escala e
            where em.musica.id = :musicaId
              and e.status = com.mathdev.ministryhub.escala.domain.StatusEscala.PUBLICADA
              and e.fim <= :agora
            """)
    Page<EscalaMusica> execucoesDaMusica(Long musicaId, OffsetDateTime agora, Pageable pagina);
}
