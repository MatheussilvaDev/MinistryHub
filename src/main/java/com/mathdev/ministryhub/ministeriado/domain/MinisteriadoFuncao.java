package com.mathdev.ministryhub.ministeriado.domain;

import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.TenantId;

import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.shared.domain.EntidadeAuditavel;

/**
 * Uma função de um ministeriado, com o {@link TipoMinisteriado} dele nela.
 *
 * <p>É entidade própria, e não um {@code @ManyToMany} entre ministeriado e função, porque o
 * vínculo tem um dado seu (o tipo). Só o {@link Ministeriado} cria e altera vínculos: o
 * construtor e {@link #alterarTipo} não são públicos.
 */
@Entity
@Table(name = "ministeriado_funcao")
public class MinisteriadoFuncao extends EntidadeAuditavel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Preenchido pelo Hibernate com o ministério da sessão ao inserir; nunca vem da requisição. */
    @TenantId
    @Column(name = "ministerio_id", nullable = false, updatable = false)
    private Long ministerioId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ministeriado_id", nullable = false, updatable = false)
    private Ministeriado ministeriado;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "funcao_id", nullable = false, updatable = false)
    private Funcao funcao;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_ministeriado", nullable = false, length = 20)
    private TipoMinisteriado tipoMinisteriado;

    protected MinisteriadoFuncao() {
        // Exigido pelo JPA.
    }

    MinisteriadoFuncao(Ministeriado ministeriado, Funcao funcao, TipoMinisteriado tipoMinisteriado) {
        this.ministeriado = Objects.requireNonNull(ministeriado, "ministeriado");
        this.funcao = Objects.requireNonNull(funcao, "funcao");
        this.tipoMinisteriado = Objects.requireNonNull(tipoMinisteriado, "tipoMinisteriado");
    }

    void alterarTipo(TipoMinisteriado tipoMinisteriado) {
        this.tipoMinisteriado = Objects.requireNonNull(tipoMinisteriado, "tipoMinisteriado");
    }

    public Long getId() {
        return id;
    }

    public Funcao getFuncao() {
        return funcao;
    }

    public TipoMinisteriado getTipoMinisteriado() {
        return tipoMinisteriado;
    }
}
