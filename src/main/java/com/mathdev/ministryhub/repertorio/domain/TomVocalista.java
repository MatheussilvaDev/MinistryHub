package com.mathdev.ministryhub.repertorio.domain;

import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.TenantId;

import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.shared.domain.EntidadeAuditavel;

/**
 * O tom em que um vocalista canta uma música. Um por par música e ministeriado (índice único).
 *
 * <p>Entidade própria porque o vínculo tem um dado seu (o tom). Só a {@link Musica} cria e
 * altera: o construtor e {@link #alterarTom} não são públicos.
 */
@Entity
@Table(name = "tom_vocalista")
public class TomVocalista extends EntidadeAuditavel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Preenchido pelo Hibernate com o ministério da sessão ao inserir; nunca vem da requisição. */
    @TenantId
    @Column(name = "ministerio_id", nullable = false, updatable = false)
    private Long ministerioId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "musica_id", nullable = false, updatable = false)
    private Musica musica;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ministeriado_id", nullable = false, updatable = false)
    private Ministeriado ministeriado;

    @Convert(converter = TomConverter.class)
    @Column(nullable = false, length = Tom.TAMANHO_MAX)
    private Tom tom;

    protected TomVocalista() {
        // Exigido pelo JPA.
    }

    TomVocalista(Musica musica, Ministeriado ministeriado, Tom tom) {
        this.musica = Objects.requireNonNull(musica, "musica");
        this.ministeriado = Objects.requireNonNull(ministeriado, "ministeriado");
        this.tom = Objects.requireNonNull(tom, "tom");
    }

    void alterarTom(Tom tom) {
        this.tom = Objects.requireNonNull(tom, "tom");
    }

    public Long getId() {
        return id;
    }

    public Ministeriado getMinisteriado() {
        return ministeriado;
    }

    public Tom getTom() {
        return tom;
    }
}
