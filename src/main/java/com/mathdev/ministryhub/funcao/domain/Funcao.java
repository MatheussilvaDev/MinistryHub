package com.mathdev.ministryhub.funcao.domain;

import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.TenantId;

import com.mathdev.ministryhub.shared.domain.EntidadeAuditavel;

/**
 * Uma função que o ministeriado exerce no ministério: uma voz, um instrumento ou outra.
 *
 * <p>Por ministério: cada ministério tem a própria lista, começando pelas {@link FuncoesPadrao}.
 * O nome é único dentro do ministério sem diferenciar maiúsculas; quem confere é o serviço,
 * com o índice único do banco como rede de segurança.
 *
 * <p>Função em uso não é excluída, só desativada. Desativada, continua nos vínculos que já
 * tem, mas não entra em vínculos novos (regra conferida em {@code Ministeriado}).
 */
@Entity
@Table(name = "funcao")
public class Funcao extends EntidadeAuditavel {

    public static final int NOME_MIN = 2;
    public static final int NOME_MAX = 60;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Preenchido pelo Hibernate com o ministério da sessão ao inserir; nunca vem da requisição. */
    @TenantId
    @Column(name = "ministerio_id", nullable = false, updatable = false)
    private Long ministerioId;

    @Column(nullable = false, length = NOME_MAX)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoFuncao tipo;

    @Column(nullable = false)
    private boolean ativa;

    protected Funcao() {
        // Exigido pelo JPA.
    }

    private Funcao(String nome, TipoFuncao tipo) {
        this.nome = nomeValido(nome);
        this.tipo = Objects.requireNonNull(tipo, "tipo");
        this.ativa = true;
    }

    /** Nova função, sempre ativa. O ministério é o da sessão do Hibernate ao gravar. */
    public static Funcao criar(String nome, TipoFuncao tipo) {
        return new Funcao(nome, tipo);
    }

    /** Troca nome e tipo juntos, como chegam no {@code PUT}. Se um for inválido, nada muda. */
    public void alterar(String nome, TipoFuncao tipo) {
        String nomeNovo = nomeValido(nome);
        this.tipo = Objects.requireNonNull(tipo, "tipo");
        this.nome = nomeNovo;
    }

    /** Idempotente: ativar uma função já ativa não muda nada. */
    public void ativar() {
        this.ativa = true;
    }

    /** Idempotente: desativar uma função já desativada não muda nada. */
    public void desativar() {
        this.ativa = false;
    }

    /**
     * Remove os espaços das pontas e confere o tamanho. A API já valida o corpo antes de
     * chegar aqui (ver {@code SalvarFuncaoRequest}); esta checagem garante a regra para
     * qualquer outro chamador, por isso um nome inválido aqui é erro de programação.
     */
    private static String nomeValido(String nome) {
        Objects.requireNonNull(nome, "nome");
        String limpo = nome.strip();
        if (limpo.length() < NOME_MIN || limpo.length() > NOME_MAX) {
            throw new IllegalArgumentException(
                    "Nome da função deve ter entre " + NOME_MIN + " e " + NOME_MAX + " caracteres.");
        }
        return limpo;
    }

    public Long getId() {
        return id;
    }

    public Long getMinisterioId() {
        return ministerioId;
    }

    public String getNome() {
        return nome;
    }

    public TipoFuncao getTipo() {
        return tipo;
    }

    public boolean isAtiva() {
        return ativa;
    }
}
