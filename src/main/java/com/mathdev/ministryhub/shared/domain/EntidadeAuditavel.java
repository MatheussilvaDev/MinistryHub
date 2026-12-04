package com.mathdev.ministryhub.shared.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

/**
 * Base das entidades com as colunas de auditoria {@code criado_em} e {@code atualizado_em}
 * ({@code timestamptz not null} em toda tabela).
 *
 * <p>Os valores são preenchidos pelo próprio JPA antes de inserir e de atualizar; não há setters.
 */
@MappedSuperclass
public abstract class EntidadeAuditavel {

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    @PrePersist
    void antesDeInserir() {
        Instant agora = agora();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
    }

    @PreUpdate
    void antesDeAtualizar() {
        this.atualizadoEm = agora();
    }

    /**
     * O {@code timestamptz} do PostgreSQL guarda microssegundos, e o relógio do Java pode ter
     * nanossegundos. Cortando aqui, o valor devolvido logo após salvar é o mesmo que um GET lê do banco.
     */
    private static Instant agora() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }
}
