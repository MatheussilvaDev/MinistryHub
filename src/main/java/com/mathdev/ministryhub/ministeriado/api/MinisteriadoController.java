package com.mathdev.ministryhub.ministeriado.api;

import java.net.URI;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.mathdev.ministryhub.ministeriado.application.MinisteriadoDetalhe;
import com.mathdev.ministryhub.ministeriado.application.MinisteriadoService;
import com.mathdev.ministryhub.ministeriado.domain.StatusMinisteriado;
import com.mathdev.ministryhub.ministeriado.domain.TipoMinisteriado;
import com.mathdev.ministryhub.shared.api.PaginaResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Rotas por ministério: exigem o cabeçalho {@code X-Ministerio-Id} (ver {@code TenantFilter}).
 * Escrita em ministério inativo recebe 409 no próprio filtro, antes de chegar aqui.
 */
@Tag(name = "Ministeriados", description = "Pessoas do ministério e suas funções, como SERVO ou em "
        + "PREPARACAO em cada uma.")
@RestController
@RequestMapping("/ministeriados")
public class MinisteriadoController {

    static final int TAMANHO_PADRAO = 20;
    static final int TAMANHO_MAXIMO = 100;

    private final MinisteriadoService servico;

    public MinisteriadoController(MinisteriadoService servico) {
        this.servico = servico;
    }

    /**
     * Filtros opcionais e combináveis; sem nenhum, lista todos. Ordenado por nome.
     * {@code page} começa em 0; {@code size} fora de 1 a 100 dá 400.
     */
    @Operation(
            summary = "Lista os ministeriados",
            description = "Filtros opcionais e combináveis; ordenado por nome.",
            parameters = {
                @Parameter(name = "funcaoId", description = "Só quem tem esta função."),
                @Parameter(name = "status", description = "ATIVO ou INATIVO."),
                @Parameter(name = "tipo", description = "Só quem é SERVO ou está em PREPARACAO em alguma "
                        + "função (ou na funcaoId, se informada)."),
                @Parameter(name = "nome", description = "Trecho do nome, sem diferenciar maiúsculas e acentos."),
                @Parameter(name = "page", description = "Página, começando em 0."),
                @Parameter(name = "size", description = "Itens por página, de 1 a 100 (padrão 20).")})
    @GetMapping
    PaginaResponse<MinisteriadoResponse> listar(
            @RequestParam(required = false) @Nullable Long funcaoId,
            @RequestParam(required = false) @Nullable StatusMinisteriado status,
            @RequestParam(required = false) @Nullable TipoMinisteriado tipo,
            @RequestParam(required = false) @Nullable String nome,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Deve ser maior ou igual a {value}.") int page,
            @RequestParam(defaultValue = "" + TAMANHO_PADRAO)
            @Min(value = 1, message = "Deve ser maior ou igual a {value}.")
            @Max(value = TAMANHO_MAXIMO, message = "Deve ser menor ou igual a {value}.") int size) {

        return PaginaResponse.de(
                servico.listar(funcaoId, status, tipo, nome, page, size), MinisteriadoResponse::de);
    }

    @Operation(summary = "Busca um ministeriado")
    @GetMapping("/{id}")
    MinisteriadoResponse buscar(@PathVariable Long id) {
        return MinisteriadoResponse.de(servico.buscar(id));
    }

    @Operation(
            summary = "Cadastra um ministeriado",
            description = "Se já existe uma pessoa com o e-mail (em qualquer ministério), o ministeriado é "
                    + "ligado a ela e o nome salvo é mantido. Pessoa que já é ministeriado deste "
                    + "ministério: 409.")
    @ApiResponse(responseCode = "201", description = "Ministeriado criado; o Location aponta para ele.")
    @PostMapping
    ResponseEntity<MinisteriadoResponse> criar(@Valid @RequestBody SalvarMinisteriadoRequest request) {
        MinisteriadoDetalhe criado = servico.criar(request.paraDados());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criado.ministeriado().getId())
                .toUri();
        return ResponseEntity.created(location).body(MinisteriadoResponse.de(criado));
    }

    @Operation(
            summary = "Altera um ministeriado",
            description = "Substitui a lista inteira de funções. Nome e e-mail só mudam se a pessoa estiver "
                    + "só neste ministério; senão, 409.")
    @PutMapping("/{id}")
    MinisteriadoResponse alterar(@PathVariable Long id, @Valid @RequestBody SalvarMinisteriadoRequest request) {
        return MinisteriadoResponse.de(servico.alterar(id, request.paraDados()));
    }

    @Operation(
            summary = "Ativa ou inativa um ministeriado",
            description = "Inativo não pode ser escalado, mas continua no histórico; ao reativar, mantém as funções.")
    @PatchMapping("/{id}/status")
    MinisteriadoResponse alterarStatus(
            @PathVariable Long id, @Valid @RequestBody AlterarStatusMinisteriadoRequest request) {
        return MinisteriadoResponse.de(servico.alterarStatus(id, request.status()));
    }

    @Operation(
            summary = "Exclui um ministeriado",
            description = "Remove as funções e os tons dele; a pessoa só é apagada se não estiver em outro "
                    + "ministério. Ministeriado em alguma escala não é excluído (409): veja podeExcluir.")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void excluir(@PathVariable Long id) {
        servico.excluir(id);
    }
}
