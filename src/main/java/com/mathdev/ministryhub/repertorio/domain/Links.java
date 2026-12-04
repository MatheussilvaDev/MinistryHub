package com.mathdev.ministryhub.repertorio.domain;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/** Regra dos links da música (cifra e referência): URL absoluta {@code http} ou {@code https}. */
public final class Links {

    public static final int TAMANHO_MAX = 500;

    private Links() {
    }

    /**
     * Se o texto é uma URL {@code http} ou {@code https} com host, por exemplo
     * {@code https://www.cifraclub.com.br/...}. Recusa {@code ftp:}, {@code javascript:},
     * caminhos relativos e texto com espaços.
     */
    public static boolean ehHttp(String texto) {
        try {
            URI uri = new URI(texto);
            String esquema = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            return (esquema.equals("http") || esquema.equals("https")) && uri.getHost() != null;
        } catch (URISyntaxException e) {
            return false;
        }
    }
}
