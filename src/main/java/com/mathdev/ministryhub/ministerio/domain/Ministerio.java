package com.mathdev.ministryhub.ministerio.domain;

import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.mathdev.ministryhub.shared.domain.EntidadeAuditavel;

/**
 * O ministério é o tenant da aplicação: as entidades por ministério apontam para ele pelo
 * {@code ministerio_id}. Ele mesmo é global, por isso não tem {@code @TenantId}.
 *
 * <p>Não é excluído, só inativado, para preservar o histórico (escalas, repertório).
 * O nome não é único.
 */
@Entity
@Table(name = "ministerio")
public class Ministerio extends EntidadeAuditavel {

    public static final int NOME_MIN = 2;
    public static final int NOME_MAX = 120;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = NOME_MAX)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusMinisterio status;

    protected Ministerio() {
        // Exigido pelo JPA.
    }

    private Ministerio(String nome) {
        this.nome = nomeValido(nome);
        this.status = StatusMinisterio.ATIVO;
    }

    /** Novo ministério, sempre {@link StatusMinisterio#ATIVO}. */
    public static Ministerio criar(String nome) {
        return new Ministerio(nome);
    }

    public void renomear(String nome) {
        this.nome = nomeValido(nome);
    }

    /** Idempotente: ativar um ministério já ativo não muda nada. */
    public void ativar() {
        this.status = StatusMinisterio.ATIVO;
    }

    /** Idempotente: inativar um ministério já inativo não muda nada. */
    public void inativar() {
        this.status = StatusMinisterio.INATIVO;
    }

    public boolean isAtivo() {
        return status == StatusMinisterio.ATIVO;
    }

    /**
     * Remove os espaços das pontas e confere o tamanho. A API já valida o corpo antes de
     * chegar aqui (ver {@code SalvarMinisterioRequest}); esta checagem garante a regra para
     * qualquer outro chamador, por isso um nome inválido aqui é erro de programação.
     */
    private static String nomeValido(String nome) {
        Objects.requireNonNull(nome, "nome");
        String limpo = nome.strip();
        if (limpo.length() < NOME_MIN || limpo.length() > NOME_MAX) {
            throw new IllegalArgumentException(
                    "Nome do ministério deve ter entre " + NOME_MIN + " e " + NOME_MAX + " caracteres.");
        }
        return limpo;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public StatusMinisterio getStatus() {
        return status;
    }
}
