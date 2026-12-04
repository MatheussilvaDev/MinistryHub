package com.mathdev.ministryhub.shared.tenant.support;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.TenantId;

import com.mathdev.ministryhub.shared.domain.EntidadeAuditavel;

/**
 * Entidade por ministério que só existe nos testes, para provar o isolamento antes de
 * existir a primeira entidade real ({@code Funcao}, etapa 4). Segue o mesmo molde que as
 * entidades reais vão seguir: {@code @TenantId Long ministerioId}, sem setter.
 */
@Entity
@Table(name = "nota_teste")
public class NotaTeste extends EntidadeAuditavel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Preenchido pelo Hibernate com o ministério da sessão ao inserir; nunca vem da requisição. */
    @TenantId
    @Column(name = "ministerio_id", nullable = false, updatable = false)
    private Long ministerioId;

    @Column(nullable = false, length = 200)
    private String texto;

    protected NotaTeste() {
        // Exigido pelo JPA.
    }

    public NotaTeste(String texto) {
        this.texto = texto;
    }

    public void alterarTexto(String texto) {
        this.texto = texto;
    }

    public Long getId() {
        return id;
    }

    public Long getMinisterioId() {
        return ministerioId;
    }

    public String getTexto() {
        return texto;
    }
}
