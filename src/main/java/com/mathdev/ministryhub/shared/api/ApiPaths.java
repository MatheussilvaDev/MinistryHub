package com.mathdev.ministryhub.shared.api;

/** Caminhos comuns da API. */
public final class ApiPaths {

    /**
     * Prefixo aplicado automaticamente a todos os {@code @RestController} da aplicação
     * (ver {@code shared.infra.WebConfig}). Os controllers declaram só o caminho do recurso,
     * por exemplo {@code @RequestMapping("/ministerios")}.
     */
    public static final String PREFIXO = "/api/v1";

    private ApiPaths() {
    }
}
