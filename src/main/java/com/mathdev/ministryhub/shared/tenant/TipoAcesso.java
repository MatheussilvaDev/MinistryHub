package com.mathdev.ministryhub.shared.tenant;

/** Se a requisição só lê dados do ministério ou se pode alterá-los. */
public enum TipoAcesso {

    LEITURA,
    ESCRITA;

    /** {@code GET} e {@code HEAD} são leitura; qualquer outro método conta como escrita. */
    public static TipoAcesso doMetodo(String metodoHttp) {
        return switch (metodoHttp) {
            case "GET", "HEAD" -> LEITURA;
            default -> ESCRITA;
        };
    }
}
