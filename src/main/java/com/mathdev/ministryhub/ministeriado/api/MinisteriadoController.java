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

/**
 * Rotas por ministério: exigem o cabeçalho {@code X-Ministerio-Id} (ver {@code TenantFilter}).
 * Escrita em ministério inativo recebe 409 no próprio filtro, antes de chegar aqui.
 */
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

    @GetMapping("/{id}")
    MinisteriadoResponse buscar(@PathVariable Long id) {
        return MinisteriadoResponse.de(servico.buscar(id));
    }

    @PostMapping
    ResponseEntity<MinisteriadoResponse> criar(@Valid @RequestBody SalvarMinisteriadoRequest request) {
        MinisteriadoDetalhe criado = servico.criar(request.paraDados());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criado.ministeriado().getId())
                .toUri();
        return ResponseEntity.created(location).body(MinisteriadoResponse.de(criado));
    }

    @PutMapping("/{id}")
    MinisteriadoResponse alterar(@PathVariable Long id, @Valid @RequestBody SalvarMinisteriadoRequest request) {
        return MinisteriadoResponse.de(servico.alterar(id, request.paraDados()));
    }

    @PatchMapping("/{id}/status")
    MinisteriadoResponse alterarStatus(
            @PathVariable Long id, @Valid @RequestBody AlterarStatusMinisteriadoRequest request) {
        return MinisteriadoResponse.de(servico.alterarStatus(id, request.status()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void excluir(@PathVariable Long id) {
        servico.excluir(id);
    }
}
