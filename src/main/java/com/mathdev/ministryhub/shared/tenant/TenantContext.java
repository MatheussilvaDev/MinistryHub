package com.mathdev.ministryhub.shared.tenant;

import java.util.Objects;
import java.util.Optional;

/**
 * Guarda o ministério (tenant) da requisição atual, por thread.
 *
 * <p>Quem preenche é o {@link TenantFilter}, que também limpa no fim da requisição.
 * Quem lê é o {@link MinisterioTenantResolver}, sempre que o Hibernate abre uma sessão.
 * Fora de uma requisição por ministério o contexto fica vazio, e o resolver usa o sentinela.
 */
public final class TenantContext {

    private static final ThreadLocal<Long> MINISTERIO_ATUAL = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void definir(Long ministerioId) {
        MINISTERIO_ATUAL.set(Objects.requireNonNull(ministerioId, "ministerioId"));
    }

    public static Optional<Long> atual() {
        return Optional.ofNullable(MINISTERIO_ATUAL.get());
    }

    public static void limpar() {
        MINISTERIO_ATUAL.remove();
    }
}
