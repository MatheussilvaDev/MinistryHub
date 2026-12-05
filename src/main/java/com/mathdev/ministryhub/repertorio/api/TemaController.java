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

import com.mathdev.ministryhub.repertorio.application.TemaService;
import com.mathdev.ministryhub.repertorio.domain.Tema;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Rotas por ministério, no mesmo formato de {@code /funcoes}: exigem o cabeçalho
 * {@code X-Ministerio-Id}, e escrita em ministério inativo recebe 409 no {@code TenantFilter}.
 */
@Tag(name = "Temas", description = "Temas das músicas do repertório (Adoração, "
        + "Conversão...). Todo ministério novo nasce com 8.")
@RestController
@RequestMapping("/temas")
public class TemaController {

    private final TemaService servico;

    public TemaController(TemaService servico) {
        this.servico = servico;
    }

    /** Sem paginação: um ministério tem poucos temas. Sem {@code ativo}, lista todos. */
    @Operation(
            summary = "Lista os temas",
            description = "Ordenados pela ordem, sem paginação.",
            parameters = {
                @Parameter(name = "ativo", description = "Só ativos (true) ou só desativados (false). Sem "
                        + "ele, todos.")})
    @GetMapping
    List<TemaResponse> listar(@RequestParam(required = false) @Nullable Boolean ativo) {
        return servico.listar(ativo).stream().map(TemaResponse::de).toList();
    }

    @Operation(summary = "Busca um tema")
    @GetMapping("/{id}")
    TemaResponse buscar(@PathVariable Long id) {
        return TemaResponse.de(servico.buscar(id));
    }

    @Operation(
            summary = "Cria um tema",
            description = "O nome é único no ministério, sem diferenciar maiúsculas.")
    @ApiResponse(responseCode = "201", description = "Tema criado; o Location aponta para ele.")
    @PostMapping
    ResponseEntity<TemaResponse> criar(@Valid @RequestBody SalvarTemaRequest request) {
        Tema tema = servico.criar(request.nome(), request.ordem());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(tema.getId())
                .toUri();
        return ResponseEntity.created(location).body(TemaResponse.de(tema));
    }

    @Operation(summary = "Altera nome e ordem de um tema")
    @PutMapping("/{id}")
    TemaResponse alterar(@PathVariable Long id, @Valid @RequestBody SalvarTemaRequest request) {
        return TemaResponse.de(servico.alterar(id, request.nome(), request.ordem()));
    }

    @Operation(
            summary = "Ativa ou desativa um tema",
            description = "Tema desativado não entra em vínculos novos; os existentes continuam.")
    @PatchMapping("/{id}/status")
    TemaResponse alterarStatus(
            @PathVariable Long id, @Valid @RequestBody AlterarStatusTemaRequest request) {
        return TemaResponse.de(servico.alterarStatus(id, request.ativo()));
    }

    @Operation(
            summary = "Exclui um tema",
            description = "Tema usado em música ou escala não é excluído (409): desative-o.")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void excluir(@PathVariable Long id) {
        servico.excluir(id);
    }
}
