package com.mathdev.ministryhub.ministeriado.application;

import java.time.LocalDate;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.ministeriado.domain.TipoMinisteriado;

/**
 * O que o cadastro e a edição recebem, já validado pela API. Fica na camada de aplicação para
 * que o serviço não dependa do DTO da API.
 *
 * @param dataEntrada {@code null}: hoje, no cadastro; a data atual, na edição
 */
public record DadosMinisteriado(
        String nome,
        String email,
        @Nullable LocalDate dataEntrada,
        @Nullable String observacoes,
        List<FuncaoSolicitada> funcoes) {

    public record FuncaoSolicitada(Long funcaoId, TipoMinisteriado tipo) {
    }
}
