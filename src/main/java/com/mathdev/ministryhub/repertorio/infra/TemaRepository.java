package com.mathdev.ministryhub.repertorio.infra;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.mathdev.ministryhub.repertorio.domain.Tema;

/**
 * Todas as consultas já vêm filtradas pelo ministério da sessão ({@code @TenantId} em
 * {@link Tema}); nenhum método recebe {@code ministerioId}.
 */
public interface TemaRepository extends JpaRepository<Tema, Long> {

    List<Tema> findAllByOrderByOrdemAscNomeAsc();

    List<Tema> findByAtivoOrderByOrdemAscNomeAsc(boolean ativo);

    /** A mesma regra do índice único {@code (ministerio_id, lower(nome))}. O nome chega sem espaços nas pontas. */
    @Query("select count(m) > 0 from Tema m where lower(m.nome) = lower(:nome)")
    boolean existeComNome(String nome);

    /** Igual a {@link #existeComNome}, ignorando o próprio tema (para o {@code PUT}). */
    @Query("select count(m) > 0 from Tema m where lower(m.nome) = lower(:nome) and m.id <> :id")
    boolean existeOutroComNome(String nome, Long id);
}
