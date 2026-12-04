package com.mathdev.ministryhub.shared.api;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/**
 * Uma página de resultados. Formato próprio, em vez de devolver o {@link Page} do Spring, para
 * que o JSON da API não mude se a serialização do Spring mudar. {@code pagina} começa em 0.
 */
public record PaginaResponse<T>(
        List<T> conteudo, int pagina, int tamanho, long totalElementos, int totalPaginas) {

    public static <E, T> PaginaResponse<T> de(Page<E> pagina, Function<E, T> conversor) {
        return new PaginaResponse<>(
                pagina.getContent().stream().map(conversor).toList(),
                pagina.getNumber(),
                pagina.getSize(),
                pagina.getTotalElements(),
                pagina.getTotalPages());
    }
}
