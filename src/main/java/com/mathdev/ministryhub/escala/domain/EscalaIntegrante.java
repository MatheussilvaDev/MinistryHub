package com.mathdev.ministryhub.escala.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.funcao.domain.TipoFuncao;
import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.shared.domain.EntidadeAuditavel;

/**
 * Um ministeriado escalado, com as funções em que serve nesta escala e a confirmação dele.
 *
 * <p>Uma pessoa aparece uma vez por escala (índice único {@code (escala_id, ministeriado_id)}),
 * podendo ter mais de uma função, por isso a confirmação é por integrante, e não por função.
 *
 * <p>Só a {@link Escala} cria e altera integrantes: o construtor e os métodos que mudam o
 * estado não são públicos. As regras (ministeriado ativo, função dele e ativa) ficam lá.
 */
@Entity
@Table(name = "escala_integrante")
public class EscalaIntegrante extends EntidadeAuditavel {

    public static final int MOTIVO_RECUSA_MAX = 200;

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

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ministeriado_id", nullable = false, updatable = false)
    private Ministeriado ministeriado;

    /** {@code @ManyToMany} simples, como os momentos da música: o vínculo não tem dado próprio. */
    @ManyToMany
    @JoinTable(
            name = "escala_integrante_funcao",
            joinColumns = @JoinColumn(name = "escala_integrante_id"),
            inverseJoinColumns = @JoinColumn(name = "funcao_id"))
    private Set<Funcao> funcoes = new HashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Confirmacao confirmacao;

    @Enumerated(EnumType.STRING)
    @Column(name = "confirmacao_origem", length = 20)
    private @Nullable ConfirmacaoOrigem confirmacaoOrigem;

    @Column(name = "confirmacao_em")
    private @Nullable Instant confirmacaoEm;

    @Column(name = "motivo_recusa", length = MOTIVO_RECUSA_MAX)
    private @Nullable String motivoRecusa;

    protected EscalaIntegrante() {
        // Exigido pelo JPA.
    }

    /** Todo integrante novo nasce {@link Confirmacao#PENDENTE}, sem origem nem data. */
    EscalaIntegrante(Escala escala, Ministeriado ministeriado, Collection<Funcao> funcoes) {
        this.escala = Objects.requireNonNull(escala, "escala");
        this.ministeriado = Objects.requireNonNull(ministeriado, "ministeriado");
        this.confirmacao = Confirmacao.PENDENTE;
        substituirFuncoes(funcoes);
    }

    /**
     * Troca as funções pelas informadas, mantendo as que continuam (sem apagar e recriar a
     * linha da tabela de ligação). As regras de cada função nova a {@link Escala} confere antes.
     */
    void substituirFuncoes(Collection<Funcao> novas) {
        Objects.requireNonNull(novas, "novas");
        funcoes.removeIf(atual -> novas.stream().noneMatch(nova -> Escala.mesmaFuncao(atual, nova)));
        for (Funcao nova : novas) {
            if (!temFuncao(nova)) {
                funcoes.add(nova);
            }
        }
    }

    /**
     * Registra a confirmação, com quem registrou e quando. O motivo só é guardado na recusa;
     * nos outros casos, é apagado. Motivo em branco vira {@code null}.
     */
    void registrarConfirmacao(
            Confirmacao confirmacao, ConfirmacaoOrigem origem, @Nullable String motivo, Instant agora) {
        String motivoValido = confirmacao == Confirmacao.RECUSADO ? motivoValido(motivo) : null;
        this.confirmacao = Objects.requireNonNull(confirmacao, "confirmacao");
        this.confirmacaoOrigem = Objects.requireNonNull(origem, "origem");
        this.confirmacaoEm = Objects.requireNonNull(agora, "agora");
        this.motivoRecusa = motivoValido;
    }

    boolean temFuncao(Funcao funcao) {
        return funcoes.stream().anyMatch(atual -> Escala.mesmaFuncao(atual, funcao));
    }

    /** Se alguma função dele <b>nesta escala</b> é do tipo informado. */
    public boolean temFuncaoDoTipo(TipoFuncao tipo) {
        return funcoes.stream().anyMatch(funcao -> funcao.getTipo() == tipo);
    }

    boolean ehDoMinisteriado(Long ministeriadoId) {
        return ministeriado.getId() != null && ministeriado.getId().equals(ministeriadoId);
    }

    /** A API já limita o tamanho (400); aqui um motivo longo demais é erro de programação. */
    private static @Nullable String motivoValido(@Nullable String motivo) {
        if (motivo == null || motivo.isBlank()) {
            return null;
        }
        String limpo = motivo.strip();
        if (limpo.length() > MOTIVO_RECUSA_MAX) {
            throw new IllegalArgumentException(
                    "Motivo da recusa deve ter no máximo " + MOTIVO_RECUSA_MAX + " caracteres.");
        }
        return limpo;
    }

    public Long getId() {
        return id;
    }

    public Ministeriado getMinisteriado() {
        return ministeriado;
    }

    /** Só leitura: as funções mudam pela {@link Escala}. */
    public Set<Funcao> getFuncoes() {
        return Collections.unmodifiableSet(funcoes);
    }

    public Confirmacao getConfirmacao() {
        return confirmacao;
    }

    public @Nullable ConfirmacaoOrigem getConfirmacaoOrigem() {
        return confirmacaoOrigem;
    }

    public @Nullable Instant getConfirmacaoEm() {
        return confirmacaoEm;
    }

    public @Nullable String getMotivoRecusa() {
        return motivoRecusa;
    }
}
