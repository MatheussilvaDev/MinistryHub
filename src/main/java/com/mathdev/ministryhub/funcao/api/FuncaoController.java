package com.mathdev.ministryhub.funcao.api;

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

import com.mathdev.ministryhub.funcao.application.FuncaoService;
import com.mathdev.ministryhub.funcao.domain.Funcao;

/**
 * Rotas por ministério: exigem o cabeçalho {@code X-Ministerio-Id} (ver {@code TenantFilter}).
 * Escrita em ministério inativo recebe 409 no próprio filtro, antes de chegar aqui.
 */
@RestController
@RequestMapping("/funcoes")
public class FuncaoController {

    private final FuncaoService servico;

    public FuncaoController(FuncaoService servico) {
        this.servico = servico;
    }

    /** Sem paginação: um ministério tem poucas funções. Sem {@code ativa}, lista todas. */
    @GetMapping
    List<FuncaoResponse> listar(@RequestParam(required = false) @Nullable Boolean ativa) {
        return servico.listar(ativa).stream().map(FuncaoResponse::de).toList();
    }

    @GetMapping("/{id}")
    FuncaoResponse buscar(@PathVariable Long id) {
        return FuncaoResponse.de(servico.buscar(id));
    }

    @PostMapping
    ResponseEntity<FuncaoResponse> criar(@Valid @RequestBody SalvarFuncaoRequest request) {
        Funcao funcao = servico.criar(request.nome(), request.tipo());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(funcao.getId())
                .toUri();
        return ResponseEntity.created(location).body(FuncaoResponse.de(funcao));
    }

    @PutMapping("/{id}")
    FuncaoResponse alterar(@PathVariable Long id, @Valid @RequestBody SalvarFuncaoRequest request) {
        return FuncaoResponse.de(servico.alterar(id, request.nome(), request.tipo()));
    }

    @PatchMapping("/{id}/status")
    FuncaoResponse alterarStatus(@PathVariable Long id, @Valid @RequestBody AlterarStatusFuncaoRequest request) {
        return FuncaoResponse.de(servico.alterarStatus(id, request.ativa()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void excluir(@PathVariable Long id) {
        servico.excluir(id);
    }
}
