package com.mathdev.ministryhub.repertorio.api;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;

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

import com.mathdev.ministryhub.repertorio.application.MomentoLiturgicoService;
import com.mathdev.ministryhub.repertorio.domain.MomentoLiturgico;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Rotas por ministério, no mesmo formato de {@code /funcoes}: exigem o cabeçalho
 * {@code X-Ministerio-Id}, e escrita em ministério inativo recebe 409 no {@code TenantFilter}.
 */
@Tag(name = "Momentos litúrgicos", description = "Momentos da celebração em que uma música cabe (Entrada, "
        + "Comunhão...). Todo ministério nasce com 13.")
@RestController
@RequestMapping("/momentos")
public class MomentoLiturgicoController {

    private final MomentoLiturgicoService servico;

    public MomentoLiturgicoController(MomentoLiturgicoService servico) {
        this.servico = servico;
    }

    /** Sem paginação: um ministério tem poucos momentos. Sem {@code ativo}, lista todos. */
    @Operation(
            summary = "Lista os momentos",
            description = "Ordenados pela ordem, sem paginação.",
            parameters = {
                @Parameter(name = "ativo", description = "Só ativos (true) ou só desativados (false). Sem "
                        + "ele, todos.")})
    @GetMapping
    List<MomentoLiturgicoResponse> listar(@RequestParam(required = false) @Nullable Boolean ativo) {
        return servico.listar(ativo).stream().map(MomentoLiturgicoResponse::de).toList();
    }

    @Operation(summary = "Busca um momento")
    @GetMapping("/{id}")
    MomentoLiturgicoResponse buscar(@PathVariable Long id) {
        return MomentoLiturgicoResponse.de(servico.buscar(id));
    }

    @Operation(
            summary = "Cria um momento",
            description = "O nome é único no ministério, sem diferenciar maiúsculas.")
    @ApiResponse(responseCode = "201", description = "Momento criado; o Location aponta para ele.")
    @PostMapping
    ResponseEntity<MomentoLiturgicoResponse> criar(@Valid @RequestBody SalvarMomentoLiturgicoRequest request) {
        MomentoLiturgico momento = servico.criar(request.nome(), request.ordem());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(momento.getId())
                .toUri();
        return ResponseEntity.created(location).body(MomentoLiturgicoResponse.de(momento));
    }

    @Operation(summary = "Altera nome e ordem de um momento")
    @PutMapping("/{id}")
    MomentoLiturgicoResponse alterar(@PathVariable Long id, @Valid @RequestBody SalvarMomentoLiturgicoRequest request) {
        return MomentoLiturgicoResponse.de(servico.alterar(id, request.nome(), request.ordem()));
    }

    @Operation(
            summary = "Ativa ou desativa um momento",
            description = "Momento desativado não entra em vínculos novos; os existentes continuam.")
    @PatchMapping("/{id}/status")
    MomentoLiturgicoResponse alterarStatus(
            @PathVariable Long id, @Valid @RequestBody AlterarStatusMomentoLiturgicoRequest request) {
        return MomentoLiturgicoResponse.de(servico.alterarStatus(id, request.ativo()));
    }

    @Operation(
            summary = "Exclui um momento",
            description = "Momento usado em música ou escala não é excluído (409): desative-o.")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void excluir(@PathVariable Long id) {
        servico.excluir(id);
    }
}
