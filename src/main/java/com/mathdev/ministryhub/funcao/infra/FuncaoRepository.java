package com.mathdev.ministryhub.funcao.infra;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.mathdev.ministryhub.funcao.domain.Funcao;

/**
 * Todas as consultas já vêm filtradas pelo ministério da sessão ({@code @TenantId} em
 * {@link Funcao}); nenhum método recebe {@code ministerioId}.
 */
public interface FuncaoRepository extends JpaRepository<Funcao, Long> {

    List<Funcao> findAllByOrderByNomeAsc();

    List<Funcao> findByAtivaOrderByNomeAsc(boolean ativa);

    /**
     * Compara com {@code lower} dos dois lados, a mesma regra do índice único
     * {@code (ministerio_id, lower(nome))}. O nome chega já sem espaços nas pontas.
     */
    @Query("select count(f) > 0 from Funcao f where lower(f.nome) = lower(:nome)")
    boolean existeComNome(String nome);

    /** Igual a {@link #existeComNome}, ignorando a própria função (para o {@code PUT}). */
    @Query("select count(f) > 0 from Funcao f where lower(f.nome) = lower(:nome) and f.id <> :id")
    boolean existeOutraComNome(String nome, Long id);
}
