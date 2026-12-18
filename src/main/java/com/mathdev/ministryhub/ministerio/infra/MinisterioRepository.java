package com.mathdev.ministryhub.ministerio.infra;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.mathdev.ministryhub.ministerio.domain.Ministerio;
import com.mathdev.ministryhub.ministerio.domain.StatusMinisterio;

public interface MinisterioRepository extends JpaRepository<Ministerio, Long> {

    /** Só o status, sem carregar a entidade: é a consulta feita a cada requisição por ministério. */
    @Query("select m.status from Ministerio m where m.id = :id")
    Optional<StatusMinisterio> buscarStatus(Long id);

    /** Usada só pela carga de dados de exemplo, para não criar o ministério de exemplo duas vezes. */
    Optional<Ministerio> findFirstByNomeOrderByIdAsc(String nome);
}
