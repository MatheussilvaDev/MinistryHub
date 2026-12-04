package com.mathdev.ministryhub.ministeriado.domain;

import java.util.Locale;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.mathdev.ministryhub.shared.domain.EntidadeAuditavel;

/**
 * Uma pessoa, independente de ministério. É <b>global</b> (sem {@code @TenantId}): a mesma
 * pessoa pode ser ministeriado de vários ministérios, e o {@link Ministeriado} é o vínculo com
 * cada um.
 *
 * <p>Quem identifica a pessoa é o e-mail, único e sempre gravado normalizado (ver
 * {@link #normalizarEmail}). Só nome e e-mail são guardados (LGPD: o mínimo necessário).
 */
@Entity
@Table(name = "pessoa")
public class Pessoa extends EntidadeAuditavel {

    public static final int NOME_MIN = 2;
    public static final int NOME_MAX = 120;
    public static final int EMAIL_MAX = 254;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = NOME_MAX)
    private String nome;

    @Column(nullable = false, length = EMAIL_MAX)
    private String email;

    protected Pessoa() {
        // Exigido pelo JPA.
    }

    private Pessoa(String nome, String email) {
        this.nome = nomeValido(nome);
        this.email = emailValido(email);
    }

    public static Pessoa criar(String nome, String email) {
        return new Pessoa(nome, email);
    }

    /**
     * Sem espaços nas pontas e em minúsculas. {@link Locale#ROOT} para que o resultado não
     * dependa do idioma da máquina (em turco, {@code "I".toLowerCase()} não é {@code "i"}).
     */
    public static String normalizarEmail(String email) {
        Objects.requireNonNull(email, "email");
        return email.strip().toLowerCase(Locale.ROOT);
    }

    /** Troca nome e e-mail juntos. Se um for inválido, nada muda. */
    public void alterarDados(String nome, String email) {
        String nomeNovo = nomeValido(nome);
        this.email = emailValido(email);
        this.nome = nomeNovo;
    }

    /** Se o nome ou o e-mail informados, depois de limpos, são diferentes dos gravados. */
    public boolean dadosDiferentesDe(String nome, String email) {
        return !this.nome.equals(nome.strip()) || !this.email.equals(normalizarEmail(email));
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
                    "Nome da pessoa deve ter entre " + NOME_MIN + " e " + NOME_MAX + " caracteres.");
        }
        return limpo;
    }

    private static String emailValido(String email) {
        String normalizado = normalizarEmail(email);
        if (normalizado.isEmpty() || normalizado.length() > EMAIL_MAX || !normalizado.contains("@")) {
            throw new IllegalArgumentException("E-mail inválido.");
        }
        return normalizado;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getEmail() {
        return email;
    }
}
