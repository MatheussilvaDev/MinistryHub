package com.mathdev.ministryhub.escala.domain;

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
import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.repertorio.domain.MomentoLiturgico;
import com.mathdev.ministryhub.repertorio.domain.Musica;
import com.mathdev.ministryhub.repertorio.domain.Tom;
import com.mathdev.ministryhub.repertorio.domain.TomConverter;
import com.mathdev.ministryhub.shared.domain.EntidadeAuditavel;

/**
 * Uma música na escala, na posição {@code ordem} (1, 2, 3... sem buracos), com o momento, o tom
 * e o vocalista. A ordem é única na escala.
 *
 * <p>Só a {@link Escala} cria e altera: o construtor e {@link #alterar} não são públicos. A
 * ordem de uma linha nunca muda; ver {@link Escala#definirMusicas} para o porquê.
 */
@Entity
@Table(name = "escala_musica")
public class EscalaMusica extends EntidadeAuditavel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Preenchido pelo Hibernate com o ministério da sessão ao inserir; nunca vem da requisição. */
    @TenantId
    @Column(name = "ministerio_id", nullable = false, updatable = false)
    private Long ministerioId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "escala_id", nullable = false, updatable = false)
    private Escala escala;

    @Column(nullable = false, updatable = false)
    private int ordem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "musica_id", nullable = false)
    private Musica musica;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "momento_id")
    private @Nullable MomentoLiturgico momento;

    @Convert(converter = TomConverter.class)
    @Column(length = Tom.TAMANHO_MAX)
    private @Nullable Tom tom;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vocalista_id")
    private @Nullable Ministeriado vocalista;

    protected EscalaMusica() {
        // Exigido pelo JPA.
    }

    EscalaMusica(Escala escala, int ordem) {
        if (ordem < 1) {
            throw new IllegalArgumentException("A ordem da música na escala começa em 1.");
        }
        this.escala = Objects.requireNonNull(escala, "escala");
        this.ordem = ordem;
    }

    void alterar(Musica musica, @Nullable MomentoLiturgico momento, @Nullable Tom tom, @Nullable Ministeriado vocalista) {
        this.musica = Objects.requireNonNull(musica, "musica");
        this.momento = momento;
        this.tom = tom;
        this.vocalista = vocalista;
    }

    boolean temVocalista(Long ministeriadoId) {
        return vocalista != null && vocalista.getId() != null && vocalista.getId().equals(ministeriadoId);
    }

    public Long getId() {
        return id;
    }

    public int getOrdem() {
        return ordem;
    }

    public Musica getMusica() {
        return musica;
    }

    public @Nullable MomentoLiturgico getMomento() {
        return momento;
    }

    public @Nullable Tom getTom() {
        return tom;
    }

    public @Nullable Ministeriado getVocalista() {
        return vocalista;
    }

    public Escala getEscala() {
        return escala;
    }
}
