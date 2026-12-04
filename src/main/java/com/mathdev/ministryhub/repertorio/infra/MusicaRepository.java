package com.mathdev.ministryhub.repertorio.infra;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import com.mathdev.ministryhub.repertorio.domain.Musica;

/**
 * Todas as consultas já vêm filtradas pelo ministério da sessão ({@code @TenantId} em
 * {@link Musica}, {@code MomentoLiturgico} e {@code TomVocalista}); nenhum método recebe
 * {@code ministerioId}.
 *
 * <p>{@code sem_acento} é a função criada na {@code V6} ({@code unaccent} imutável), a mesma do
 * índice único de música.
 */
public interface MusicaRepository extends JpaRepository<Musica, Long>, JpaSpecificationExecutor<Musica> {

    /**
     * Uma música com os momentos e os tons por vocalista (com o ministeriado e a pessoa de cada
     * um), numa consulta só. Só uma das coleções é lista, então o Hibernate aceita buscar as duas.
     */
    @Query("""
            select m from Musica m
            left join fetch m.momentos
            left join fetch m.tonsVocalistas t
            left join fetch t.ministeriado mi
            left join fetch mi.pessoa
            where m.id = :id
            """)
    Optional<Musica> buscarCompleta(Long id);

    /**
     * Segunda consulta da listagem: os momentos das músicas da página. Como elas já estão na
     * sessão, o Hibernate preenche a coleção das mesmas instâncias.
     */
    @Query("select m from Musica m left join fetch m.momentos where m.id in :ids")
    List<Musica> carregarMomentos(Collection<Long> ids);

    /** Terceira consulta da listagem: os tons por vocalista, com o nome de cada vocalista. */
    @Query("""
            select m from Musica m
            left join fetch m.tonsVocalistas t
            left join fetch t.ministeriado mi
            left join fetch mi.pessoa
            where m.id in :ids
            """)
    List<Musica> carregarTons(Collection<Long> ids);

    /**
     * Se já existe a música no ministério: mesmo título e mesmo artista, sem diferenciar
     * maiúsculas e acentos, com "sem artista" igual a artista vazio. A mesma regra do índice
     * único. Título e artista chegam sem espaços nas pontas; sem artista, {@code ""}.
     */
    @Query("""
            select count(m) > 0 from Musica m
            where function('sem_acento', lower(m.titulo)) = function('sem_acento', lower(:titulo))
              and function('sem_acento', lower(coalesce(m.artista, ''))) = function('sem_acento', lower(:artista))
            """)
    boolean existeComTituloEArtista(String titulo, String artista);

    /** Igual a {@link #existeComTituloEArtista}, ignorando a própria música (para o {@code PUT}). */
    @Query("""
            select count(m) > 0 from Musica m
            where function('sem_acento', lower(m.titulo)) = function('sem_acento', lower(:titulo))
              and function('sem_acento', lower(coalesce(m.artista, ''))) = function('sem_acento', lower(:artista))
              and m.id <> :id
            """)
    boolean existeOutraComTituloEArtista(String titulo, String artista, Long id);

    /** Se alguma música deste ministério tem o momento, ativa ou não. É a regra de "momento em uso". */
    @Query("select count(m) > 0 from Musica m join m.momentos mo where mo.id = :momentoId")
    boolean existeComMomento(Long momentoId);
}
