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

/**
 * Rotas por ministério, no mesmo formato de {@code /funcoes}: exigem o cabeçalho
 * {@code X-Ministerio-Id}, e escrita em ministério inativo recebe 409 no {@code TenantFilter}.
 */
@RestController
@RequestMapping("/momentos")
public class MomentoLiturgicoController {

    private final MomentoLiturgicoService servico;

    public MomentoLiturgicoController(MomentoLiturgicoService servico) {
        this.servico = servico;
    }

    /** Sem paginação: um ministério tem poucos momentos. Sem {@code ativo}, lista todos. */
    @GetMapping
    List<MomentoLiturgicoResponse> listar(@RequestParam(required = false) @Nullable Boolean ativo) {
        return servico.listar(ativo).stream().map(MomentoLiturgicoResponse::de).toList();
    }

    @GetMapping("/{id}")
    MomentoLiturgicoResponse buscar(@PathVariable Long id) {
        return MomentoLiturgicoResponse.de(servico.buscar(id));
    }

    @PostMapping
    ResponseEntity<MomentoLiturgicoResponse> criar(@Valid @RequestBody SalvarMomentoLiturgicoRequest request) {
        MomentoLiturgico momento = servico.criar(request.nome(), request.ordem());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(momento.getId())
                .toUri();
        return ResponseEntity.created(location).body(MomentoLiturgicoResponse.de(momento));
    }

    @PutMapping("/{id}")
    MomentoLiturgicoResponse alterar(@PathVariable Long id, @Valid @RequestBody SalvarMomentoLiturgicoRequest request) {
        return MomentoLiturgicoResponse.de(servico.alterar(id, request.nome(), request.ordem()));
    }

    @PatchMapping("/{id}/status")
    MomentoLiturgicoResponse alterarStatus(
            @PathVariable Long id, @Valid @RequestBody AlterarStatusMomentoLiturgicoRequest request) {
        return MomentoLiturgicoResponse.de(servico.alterarStatus(id, request.ativo()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void excluir(@PathVariable Long id) {
        servico.excluir(id);
    }
}
