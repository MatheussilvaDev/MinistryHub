package com.mathdev.ministryhub.repertorio.domain;

import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.TenantId;

import com.mathdev.ministryhub.shared.domain.EntidadeAuditavel;

/**
 * Um momento da celebração em que a música é cantada (Entrada, Comunhão, Louvor...).
 *
 * <p>Por ministério, como a {@code Funcao}: cada ministério tem a própria lista, começando pelos
 * {@link MomentosPadrao}, e pode renomear, desativar e criar outros. O nome é único dentro do
 * ministério sem diferenciar maiúsculas; a {@code ordem} só serve para ordenar na tela.
 *
 * <p>Momento em uso por alguma música não é excluído, só desativado. Desativado, continua nas
 * músicas que já o têm, mas não entra em vínculos novos (regra conferida em {@link Musica}).
 */
@Entity
@Table(name = "momento_liturgico")
public class MomentoLiturgico extends EntidadeAuditavel {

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

    @Column(nullable = false)
    private int ordem;

    @Column(nullable = false)
    private boolean ativo;

    protected MomentoLiturgico() {
        // Exigido pelo JPA.
    }

    private MomentoLiturgico(String nome, int ordem) {
        this.nome = nomeValido(nome);
        this.ordem = ordemValida(ordem);
        this.ativo = true;
    }

    /** Novo momento, sempre ativo. O ministério é o da sessão do Hibernate ao gravar. */
    public static MomentoLiturgico criar(String nome, int ordem) {
        return new MomentoLiturgico(nome, ordem);
    }

    /** Troca nome e ordem juntos, como chegam no {@code PUT}. Se um for inválido, nada muda. */
    public void alterar(String nome, int ordem) {
        String nomeNovo = nomeValido(nome);
        this.ordem = ordemValida(ordem);
        this.nome = nomeNovo;
    }

    /** Idempotente. */
    public void ativar() {
        this.ativo = true;
    }

    /** Idempotente. */
    public void desativar() {
        this.ativo = false;
    }

    /**
     * A API já valida o corpo antes de chegar aqui; estas checagens garantem a regra para
     * qualquer outro chamador, por isso um valor inválido aqui é erro de programação.
     */
    private static String nomeValido(String nome) {
        Objects.requireNonNull(nome, "nome");
        String limpo = nome.strip();
        if (limpo.length() < NOME_MIN || limpo.length() > NOME_MAX) {
            throw new IllegalArgumentException(
                    "Nome do momento deve ter entre " + NOME_MIN + " e " + NOME_MAX + " caracteres.");
        }
        return limpo;
    }

    private static int ordemValida(int ordem) {
        if (ordem < 0) {
            throw new IllegalArgumentException("A ordem do momento não pode ser negativa.");
        }
        return ordem;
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

    public int getOrdem() {
        return ordem;
    }

    public boolean isAtivo() {
        return ativo;
    }
}
