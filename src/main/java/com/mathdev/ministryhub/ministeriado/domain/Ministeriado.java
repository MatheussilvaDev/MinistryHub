package com.mathdev.ministryhub.ministeriado.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.funcao.domain.TipoFuncao;
import com.mathdev.ministryhub.shared.domain.EntidadeAuditavel;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

/**
 * O vínculo de uma {@link Pessoa} com um ministério, com as funções que ela exerce nele.
 *
 * <p>Por ministério ({@code @TenantId}). Uma pessoa é ministeriado uma vez só em cada
 * ministério (índice único {@code (ministerio_id, pessoa_id)}; o serviço confere antes).
 *
 * <p>Invariantes, garantidas aqui:
 * <ul>
 *   <li>pelo menos uma função, sem função repetida;</li>
 *   <li>uma função desativada não entra em vínculo novo, mas um vínculo que já existia com ela
 *       continua (desativar uma função não mexe em quem já a tem).</li>
 * </ul>
 *
 * <p>As funções são substituídas em bloco ({@link #substituirFuncoes}), como chegam no
 * {@code PUT}. O {@code orphanRemoval} apaga do banco o vínculo que sai da lista.
 */
@Entity
@Table(name = "ministeriado")
public class Ministeriado extends EntidadeAuditavel {

    public static final int OBSERVACOES_MAX = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Preenchido pelo Hibernate com o ministério da sessão ao inserir; nunca vem da requisição. */
    @TenantId
    @Column(name = "ministerio_id", nullable = false, updatable = false)
    private Long ministerioId;

    /** A pessoa não muda: para trocar de pessoa, exclui-se um ministeriado e cadastra-se outro. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pessoa_id", nullable = false, updatable = false)
    private Pessoa pessoa;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusMinisteriado status;

    @Column(name = "data_entrada", nullable = false)
    private LocalDate dataEntrada;

    @Column(length = OBSERVACOES_MAX)
    private @Nullable String observacoes;

    @OneToMany(mappedBy = "ministeriado", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MinisteriadoFuncao> funcoes = new ArrayList<>();

    protected Ministeriado() {
        // Exigido pelo JPA.
    }

    private Ministeriado(Pessoa pessoa, LocalDate dataEntrada, @Nullable String observacoes) {
        this.pessoa = Objects.requireNonNull(pessoa, "pessoa");
        this.status = StatusMinisteriado.ATIVO;
        alterarDados(dataEntrada, observacoes);
    }

    /**
     * Novo ministeriado, sempre {@link StatusMinisteriado#ATIVO}.
     *
     * @throws RegraNegocioException se alguma função estiver desativada (409)
     */
    public static Ministeriado criar(
            Pessoa pessoa, LocalDate dataEntrada, @Nullable String observacoes, List<FuncaoAtribuida> funcoes) {
        Ministeriado ministeriado = new Ministeriado(pessoa, dataEntrada, observacoes);
        ministeriado.substituirFuncoes(funcoes);
        return ministeriado;
    }

    /** Observações em branco viram {@code null}. */
    public void alterarDados(LocalDate dataEntrada, @Nullable String observacoes) {
        String observacoesValidas = observacoesValidas(observacoes);
        this.dataEntrada = Objects.requireNonNull(dataEntrada, "dataEntrada");
        this.observacoes = observacoesValidas;
    }

    /**
     * Troca a lista inteira de funções pela informada.
     *
     * <ul>
     *   <li>função que já estava na lista: o vínculo é mantido e só o tipo é atualizado, mesmo
     *       que a função tenha sido desativada depois;</li>
     *   <li>função nova na lista: precisa estar ativa;</li>
     *   <li>função que saiu da lista: o vínculo é removido.</li>
     * </ul>
     *
     * <p>O vínculo existente é atualizado no lugar, e não removido e recriado, por causa da ordem
     * em que o Hibernate grava: os {@code insert} vão antes dos {@code delete}, e recriar o mesmo
     * par ministeriado e função esbarraria no índice único antes de o antigo sair.
     *
     * <p>Tudo é conferido antes da primeira alteração: se algo for inválido, nada muda.
     *
     * @throws IllegalArgumentException se a lista estiver vazia ou repetir uma função
     *         (a API recusa os dois casos antes, com 400)
     * @throws RegraNegocioException se uma função nova estiver desativada (409)
     */
    public void substituirFuncoes(List<FuncaoAtribuida> novas) {
        validarLista(novas);
        for (FuncaoAtribuida nova : novas) {
            boolean jaTinha = vinculoCom(nova.funcao()).isPresent();
            if (!jaTinha && !nova.funcao().isAtiva()) {
                throw new RegraNegocioException(
                        "A função " + nova.funcao().getNome() + " está desativada e não pode ser atribuída.");
            }
        }

        funcoes.removeIf(atual -> novas.stream().noneMatch(nova -> mesmaFuncao(atual.getFuncao(), nova.funcao())));
        for (FuncaoAtribuida nova : novas) {
            vinculoCom(nova.funcao()).ifPresentOrElse(
                    vinculo -> vinculo.alterarTipo(nova.tipo()),
                    () -> funcoes.add(new MinisteriadoFuncao(this, nova.funcao(), nova.tipo())));
        }
    }

    /** Idempotente. As funções continuam as mesmas de antes da inativação. */
    public void ativar() {
        this.status = StatusMinisteriado.ATIVO;
    }

    /** Idempotente. Inativo não é escalado, mas mantém as funções e o histórico. */
    public void inativar() {
        this.status = StatusMinisteriado.INATIVO;
    }

    public boolean isAtivo() {
        return status == StatusMinisteriado.ATIVO;
    }

    /**
     * Se alguma função do ministeriado é do tipo informado, ativa ou não. Usado no repertório:
     * só quem tem função de voz pode ter tom por vocalista.
     */
    public boolean temFuncaoDoTipo(TipoFuncao tipo) {
        return funcoes.stream().anyMatch(vinculo -> vinculo.getFuncao().getTipo() == tipo);
    }

    /**
     * O tipo do ministeriado na função, ou vazio se a função não é dele. Usado na escala: só se
     * escala alguém numa função que é dele, e o aviso de função só com quem está em preparação
     * olha o tipo.
     */
    public Optional<TipoMinisteriado> tipoNaFuncao(Funcao funcao) {
        return vinculoCom(funcao).map(MinisteriadoFuncao::getTipoMinisteriado);
    }

    private Optional<MinisteriadoFuncao> vinculoCom(Funcao funcao) {
        return funcoes.stream().filter(vinculo -> mesmaFuncao(vinculo.getFuncao(), funcao)).findFirst();
    }

    private static void validarLista(List<FuncaoAtribuida> funcoes) {
        Objects.requireNonNull(funcoes, "funcoes");
        if (funcoes.isEmpty()) {
            throw new IllegalArgumentException("O ministeriado precisa de pelo menos uma função.");
        }
        for (int i = 0; i < funcoes.size(); i++) {
            for (int j = i + 1; j < funcoes.size(); j++) {
                if (mesmaFuncao(funcoes.get(i).funcao(), funcoes.get(j).funcao())) {
                    throw new IllegalArgumentException("A mesma função foi informada mais de uma vez.");
                }
            }
        }
    }

    /**
     * Mesma instância ou mesmo id. A instância cobre as funções ainda não gravadas (sem id,
     * como nos testes de unidade); o id cobre um proxy do Hibernate apontando para a mesma linha.
     */
    private static boolean mesmaFuncao(Funcao a, Funcao b) {
        return a == b || (a.getId() != null && a.getId().equals(b.getId()));
    }

    private static @Nullable String observacoesValidas(@Nullable String observacoes) {
        if (observacoes == null || observacoes.isBlank()) {
            return null;
        }
        String limpas = observacoes.strip();
        if (limpas.length() > OBSERVACOES_MAX) {
            throw new IllegalArgumentException(
                    "Observações devem ter no máximo " + OBSERVACOES_MAX + " caracteres.");
        }
        return limpas;
    }

    public Long getId() {
        return id;
    }

    public Long getMinisterioId() {
        return ministerioId;
    }

    public Pessoa getPessoa() {
        return pessoa;
    }

    public StatusMinisteriado getStatus() {
        return status;
    }

    public LocalDate getDataEntrada() {
        return dataEntrada;
    }

    public @Nullable String getObservacoes() {
        return observacoes;
    }

    /** Só leitura: as funções mudam por {@link #substituirFuncoes}. */
    public List<MinisteriadoFuncao> getFuncoes() {
        return Collections.unmodifiableList(funcoes);
    }
}
