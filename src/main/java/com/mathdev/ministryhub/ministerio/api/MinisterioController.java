package com.mathdev.ministryhub.ministerio.api;

import java.net.URI;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.mathdev.ministryhub.ministerio.application.MinisterioService;
import com.mathdev.ministryhub.ministerio.domain.Ministerio;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Rotas globais (não exigem {@code X-Ministerio-Id}, ver {@code RotasGlobais}).
 *
 * <p>De propósito, não há {@code GET /ministerios} (listar todos) nem {@code DELETE}: a
 * listagem espera o login, e o ministério só é inativado. Um {@code DELETE} recebe 405.
 */
@Tag(name = "Ministérios", description = "Rotas globais, sem X-Ministerio-Id. O ministério é o tenant: os "
        + "outros recursos pertencem a um ministério.")
@RestController
@RequestMapping("/ministerios")
public class MinisterioController {

    private final MinisterioService servico;

    public MinisterioController(MinisterioService servico) {
        this.servico = servico;
    }

    @Operation(
            summary = "Cria um ministério",
            description = "Cria o ministério já ativo, com as 6 funções e os 13 momentos litúrgicos padrão. "
                    + "O id devolvido vai no cabeçalho X-Ministerio-Id das outras rotas.")
    @ApiResponse(responseCode = "201", description = "Ministério criado; o Location aponta para ele.")
    @PostMapping
    ResponseEntity<MinisterioResponse> criar(@Valid @RequestBody SalvarMinisterioRequest request) {
        Ministerio ministerio = servico.criar(request.nome());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(ministerio.getId())
                .toUri();
        return ResponseEntity.created(location).body(MinisterioResponse.de(ministerio));
    }

    @Operation(summary = "Busca um ministério")
    @GetMapping("/{id}")
    MinisterioResponse buscar(@PathVariable Long id) {
        return MinisterioResponse.de(servico.buscar(id));
    }

    @Operation(
            summary = "Renomeia um ministério",
            description = "O nome não precisa ser único. Ministério inativo também pode ser renomeado.")
    @PutMapping("/{id}")
    MinisterioResponse renomear(@PathVariable Long id, @Valid @RequestBody SalvarMinisterioRequest request) {
        return MinisterioResponse.de(servico.renomear(id, request.nome()));
    }

    @Operation(
            summary = "Ativa ou inativa um ministério",
            description = "Ministério não é excluído, só inativado. Inativo continua aceitando leituras nas "
                    + "rotas por ministério; escritas recebem 409.")
    @PatchMapping("/{id}/status")
    MinisterioResponse alterarStatus(
            @PathVariable Long id, @Valid @RequestBody AlterarStatusMinisterioRequest request) {
        return MinisterioResponse.de(servico.alterarStatus(id, request.status()));
    }
}
