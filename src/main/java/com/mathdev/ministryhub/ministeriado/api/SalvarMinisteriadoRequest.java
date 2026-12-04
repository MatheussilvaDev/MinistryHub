package com.mathdev.ministryhub.ministeriado.api;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.ministeriado.application.DadosMinisteriado;
import com.mathdev.ministryhub.ministeriado.application.DadosMinisteriado.FuncaoSolicitada;
import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.ministeriado.domain.Pessoa;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Corpo de {@code POST /ministeriados} e {@code PUT /ministeriados/{id}}. Não tem
 * {@code ministerioId}: o ministério vem do cabeçalho.
 *
 * <p>O construtor compacto tira os espaços das pontas de nome e e-mail antes da validação,
 * como nos outros DTOs. As minúsculas do e-mail ficam com {@link Pessoa#normalizarEmail}.
 */
public record SalvarMinisteriadoRequest(
        @Schema(description = "Se já existe uma pessoa com o e-mail, vale o nome dela.", example = "Ana Souza")
        @NotBlank(message = "Nome é obrigatório.")
        @Size(min = Pessoa.NOME_MIN, max = Pessoa.NOME_MAX,
                message = "Nome deve ter entre {min} e {max} caracteres.")
        String nome,

        @Schema(description = "Identifica a pessoa entre ministérios; gravado em minúsculas.", example = "ana.souza@example.com")
        @NotBlank(message = "E-mail é obrigatório.")
        @Email(message = "E-mail inválido.")
        @Size(max = Pessoa.EMAIL_MAX, message = "E-mail deve ter no máximo {max} caracteres.")
        String email,

        @Schema(description = "Sem ela, hoje.", example = "2025-03-01")
        @Nullable LocalDate dataEntrada,

        @Schema(example = "Disponível só aos domingos.")
        @Size(max = Ministeriado.OBSERVACOES_MAX, message = "Observações devem ter no máximo {max} caracteres.")
        @Nullable String observacoes,

        @Schema(description = "Pelo menos uma, sem repetir. No PUT, substitui a lista inteira.")
        @NotEmpty(message = "Informe pelo menos uma função.")
        List<@NotNull(message = "Função não pode ser nula.") @Valid FuncaoDoMinisteriadoRequest> funcoes) {

    public SalvarMinisteriadoRequest {
        nome = nome == null ? null : nome.strip();
        email = email == null ? null : email.strip();
    }

    /**
     * Recusa a mesma função duas vezes na lista (400). Lista ausente ou itens sem id ficam com
     * as outras validações. O Bean Validation trata {@code isX()} como a propriedade {@code x},
     * por isso o erro sai com o nome {@code funcoesSemRepeticao}.
     */
    @AssertTrue(message = "A mesma função foi informada mais de uma vez.")
    boolean isFuncoesSemRepeticao() {
        if (funcoes == null) {
            return true;
        }
        Set<Long> vistas = new HashSet<>();
        return funcoes.stream()
                .filter(Objects::nonNull)
                .map(FuncaoDoMinisteriadoRequest::funcaoId)
                .filter(Objects::nonNull)
                .allMatch(vistas::add);
    }

    DadosMinisteriado paraDados() {
        List<FuncaoSolicitada> solicitadas = funcoes.stream()
                .map(funcao -> new FuncaoSolicitada(funcao.funcaoId(), funcao.tipoMinisteriado()))
                .toList();
        return new DadosMinisteriado(nome, email, dataEntrada, observacoes, solicitadas);
    }
}
