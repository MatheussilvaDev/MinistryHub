package com.mathdev.ministryhub.repertorio.infra;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.mathdev.ministryhub.repertorio.domain.TomVocalista;

/**
 * Os tons são criados e alterados pela {@code Musica} (cascade). Este repositório existe só
 * para a remoção em bloco quando o ministeriado é excluído.
 */
public interface TomVocalistaRepository extends JpaRepository<TomVocalista, Long> {

    /** Remove os tons do ministeriado em todas as músicas do ministério. Devolve quantos saíram. */
    @Modifying
    @Query("delete from TomVocalista t where t.ministeriado.id = :ministeriadoId")
    int excluirDoMinisteriado(Long ministeriadoId);
}
