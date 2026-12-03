package com.mathdev.ministryhub.repository;

import com.mathdev.ministryhub.model.Ministerio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;


@Repository
public interface MinisterioRepository extends JpaRepository<Ministerio, Long> {

    boolean existsByNomeIgnoreCase(String nome);
}
