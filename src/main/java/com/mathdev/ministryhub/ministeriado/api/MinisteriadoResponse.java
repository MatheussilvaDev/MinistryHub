package com.mathdev.ministryhub.ministeriado.api;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.ministeriado.application.MinisteriadoDetalhe;
import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.ministeriado.domain.Pessoa;
import com.mathdev.ministryhub.ministeriado.domain.StatusMinisteriado;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * O ministeriado com os dados da pessoa e as funções, ordenadas por nome. De propósito, não há
 * nada sobre os outros ministérios da pessoa.
 */
public record MinisteriadoResponse(
        Long id,
        @Schema(description = "A pessoa por trás do ministeriado; a mesma em todos os ministérios em que ela está.")
        Long pessoaId,
        String nome,
        String email,
        StatusMinisteriado status,
        LocalDate dataEntrada,
        @Nullable String observacoes,
        List<FuncaoDoMinisteriadoResponse> funcoes,
        @Schema(description = "false se o ministeriado está em alguma escala: nesse caso, inative-o.")
        boolean podeExcluir) {

    static MinisteriadoResponse de(MinisteriadoDetalhe detalhe) {
        Ministeriado ministeriado = detalhe.ministeriado();
        Pessoa pessoa = ministeriado.getPessoa();
        List<FuncaoDoMinisteriadoResponse> funcoes = ministeriado.getFuncoes().stream()
                .map(FuncaoDoMinisteriadoResponse::de)
                .sorted(Comparator.comparing(FuncaoDoMinisteriadoResponse::nome))
                .toList();
        return new MinisteriadoResponse(
                ministeriado.getId(),
                pessoa.getId(),
                pessoa.getNome(),
                pessoa.getEmail(),
                ministeriado.getStatus(),
                ministeriado.getDataEntrada(),
                ministeriado.getObservacoes(),
                funcoes,
                detalhe.podeExcluir());
    }
}
