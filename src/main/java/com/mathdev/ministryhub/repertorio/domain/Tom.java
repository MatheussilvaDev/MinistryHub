package com.mathdev.ministryhub.repertorio.domain;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * O tom de uma música: a nota ({@code A} a {@code G}), um acidente opcional ({@code #} ou
 * {@code b}) e {@code m} opcional para menor. Exemplos: {@code D}, {@code F#}, {@code Bb},
 * {@code C#m}.
 *
 * <p>Value object: dois tons são iguais quando o texto é igual. Enarmônicos não são convertidos
 * ({@code C#} e {@code Db} ficam como foram digitados), porque cada ministério escreve as cifras
 * de um jeito. Gravado como texto pelo {@link TomConverter}.
 */
public record Tom(String valor) {

    /** A mesma expressão do {@code CHECK} das colunas de tom no banco. */
    public static final String PADRAO = "^[A-G](#|b)?m?$";

    /** Cabe o maior tom válido ({@code C#m}) com folga; é o tamanho das colunas no banco. */
    public static final int TAMANHO_MAX = 4;

    private static final Pattern REGEX = Pattern.compile(PADRAO);
    private static final Pattern ESPACOS = Pattern.compile("\\s+");

    /** Recebe o valor já normalizado; para texto digitado, use {@link #de}. */
    public Tom {
        Objects.requireNonNull(valor, "valor");
        if (!REGEX.matcher(valor).matches()) {
            throw new IllegalArgumentException("Tom inválido: " + valor);
        }
    }

    /**
     * Normaliza e valida o texto digitado ({@code " c#M "} vira {@code C#m}).
     *
     * @throws IllegalArgumentException se não for um tom válido (a API recusa antes, com 400)
     */
    public static Tom de(String texto) {
        return new Tom(normalizar(texto));
    }

    /**
     * Tira todos os espaços, põe a nota em maiúscula e o resto em minúsculas. Assim o acidente
     * {@code b} e o {@code m} de menor saem certos mesmo digitados em maiúscula. Não valida: o
     * resultado pode continuar inválido ({@code "h"} vira {@code "H"}).
     */
    public static String normalizar(String texto) {
        Objects.requireNonNull(texto, "texto");
        String semEspacos = ESPACOS.matcher(texto).replaceAll("");
        if (semEspacos.isEmpty()) {
            return semEspacos;
        }
        return semEspacos.substring(0, 1).toUpperCase(Locale.ROOT) + semEspacos.substring(1).toLowerCase(Locale.ROOT);
    }

    @Override
    public String toString() {
        return valor;
    }
}
