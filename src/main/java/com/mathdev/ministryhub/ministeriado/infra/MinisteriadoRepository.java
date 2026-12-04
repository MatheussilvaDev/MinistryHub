package com.mathdev.ministryhub.ministeriado.infra;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;

/**
 * Todas as consultas já vêm filtradas pelo ministério da sessão ({@code @TenantId} em
 * {@link Ministeriado} e em {@code MinisteriadoFuncao}); nenhum método recebe {@code ministerioId}.
 */
public interface MinisteriadoRepository
        extends JpaRepository<Ministeriado, Long>, JpaSpecificationExecutor<Ministeriado> {

    /**
     * A página da listagem, já com a pessoa de cada ministeriado (um {@code join}, em vez de uma
     * consulta por linha). As funções vêm depois, em {@link #carregarFuncoes}: buscá-las aqui
     * multiplicaria as linhas e quebraria a paginação no banco.
     */
    @Override
    @EntityGraph(attributePaths = "pessoa")
    Page<Ministeriado> findAll(Specification<Ministeriado> filtro, Pageable pagina);

    /** Um ministeriado com a pessoa, as funções e cada função, numa consulta só. */
    @Query("""
            select m from Ministeriado m
            join fetch m.pessoa
            left join fetch m.funcoes mf
            left join fetch mf.funcao
            where m.id = :id
            """)
    Optional<Ministeriado> buscarCompleto(Long id);

    /**
     * Segunda consulta da listagem: carrega as funções dos ministeriados da página. Como eles
     * já estão na sessão, o Hibernate preenche a lista de funções das mesmas instâncias.
     */
    @Query("""
            select m from Ministeriado m
            left join fetch m.funcoes mf
            left join fetch mf.funcao
            where m.id in :ids
            """)
    List<Ministeriado> carregarFuncoes(Collection<Long> ids);

    /** Se a pessoa já é ministeriado <b>deste</b> ministério (o filtro do tenant se aplica). */
    boolean existsByPessoaId(Long pessoaId);

    /** Se algum ministeriado deste ministério tem a função. É a regra de "função em uso". */
    @Query("select count(mf) > 0 from MinisteriadoFuncao mf where mf.funcao.id = :funcaoId")
    boolean existeComFuncao(Long funcaoId);
}
