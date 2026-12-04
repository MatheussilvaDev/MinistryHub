package com.mathdev.ministryhub.repertorio.api;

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

import com.mathdev.ministryhub.repertorio.application.MusicaDetalhe;
import com.mathdev.ministryhub.repertorio.application.MusicaService;
import com.mathdev.ministryhub.repertorio.domain.Tom;
import com.mathdev.ministryhub.shared.api.PaginaResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Rotas por ministério: exigem o cabeçalho {@code X-Ministerio-Id} (ver {@code TenantFilter}).
 * Escrita em ministério inativo recebe 409 no próprio filtro, antes de chegar aqui.
 */
@Tag(name = "Músicas", description = "Repertório do ministério: sem letras, só links de cifra e referência, "
        + "com tom original e tom por vocalista.")
@RestController
@RequestMapping("/musicas")
public class MusicaController {

    static final int TAMANHO_PADRAO = 20;
    static final int TAMANHO_MAXIMO = 100;

    private final MusicaService servico;

    public MusicaController(MusicaService servico) {
        this.servico = servico;
    }

    /**
     * Busca por trecho do título ou do artista, por momento e por situação, ordenada por título.
     * Sem {@code ativa}, só as ativas: a música desativada some da busca padrão.
     * {@code page} começa em 0; {@code size} fora de 1 a 100 dá 400.
     */
    @Operation(
            summary = "Busca músicas",
            description = "Ordenado por título.",
            parameters = {
                @Parameter(name = "busca", description = "Trecho do título ou do artista, sem diferenciar "
                        + "maiúsculas e acentos."),
                @Parameter(name = "momentoId", description = "Só músicas deste momento litúrgico."),
                @Parameter(name = "ativa", description = "true (padrão) para as ativas, false para as desativadas."),
                @Parameter(name = "page", description = "Página, começando em 0."),
                @Parameter(name = "size", description = "Itens por página, de 1 a 100 (padrão 20).")})
    @GetMapping
    PaginaResponse<MusicaResponse> listar(
            @RequestParam(required = false) @Nullable String busca,
            @RequestParam(required = false) @Nullable Long momentoId,
            @RequestParam(defaultValue = "true") boolean ativa,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Deve ser maior ou igual a {value}.") int page,
            @RequestParam(defaultValue = "" + TAMANHO_PADRAO)
            @Min(value = 1, message = "Deve ser maior ou igual a {value}.")
            @Max(value = TAMANHO_MAXIMO, message = "Deve ser menor ou igual a {value}.") int size) {

        return PaginaResponse.de(servico.listar(busca, momentoId, ativa, page, size), MusicaResponse::de);
    }

    @Operation(summary = "Busca uma música")
    @GetMapping("/{id}")
    MusicaResponse buscar(@PathVariable Long id) {
        return MusicaResponse.de(servico.buscar(id));
    }

    @Operation(
            summary = "Cadastra uma música",
            description = "Título e artista não se repetem no ministério (sem diferenciar maiúsculas e acentos): 409.")
    @ApiResponse(responseCode = "201", description = "Música criada; o Location aponta para ela.")
    @PostMapping
    ResponseEntity<MusicaResponse> criar(@Valid @RequestBody SalvarMusicaRequest request) {
        MusicaDetalhe criada = servico.criar(request.paraDados(), request.momentoIdsOuVazia());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criada.musica().getId())
                .toUri();
        return ResponseEntity.created(location).body(MusicaResponse.de(criada));
    }

    @Operation(
            summary = "Altera uma música",
            description = "Substitui todos os campos, inclusive a lista de momentos.")
    @PutMapping("/{id}")
    MusicaResponse alterar(@PathVariable Long id, @Valid @RequestBody SalvarMusicaRequest request) {
        return MusicaResponse.de(servico.alterar(id, request.paraDados(), request.momentoIdsOuVazia()));
    }

    @Operation(
            summary = "Ativa ou desativa uma música",
            description = "Música desativada some da busca padrão e não entra em escalas novas.")
    @PatchMapping("/{id}/status")
    MusicaResponse alterarStatus(@PathVariable Long id, @Valid @RequestBody AlterarStatusMusicaRequest request) {
        return MusicaResponse.de(servico.alterarStatus(id, request.ativa()));
    }

    @Operation(
            summary = "Exclui uma música",
            description = "Música usada em alguma escala não é excluída (409): desative-a.")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void excluir(@PathVariable Long id) {
        servico.excluir(id);
    }

    /** Cria ou troca o tom do vocalista na música; nos dois casos, 200 com a música inteira. */
    @Operation(
            summary = "Define o tom de um vocalista",
            description = "Cria ou troca o tom. Só para ministeriado ativo com alguma função de voz (409).")
    @PutMapping("/{id}/tons/{ministeriadoId}")
    MusicaResponse definirTom(
            @PathVariable Long id, @PathVariable Long ministeriadoId,
            @Valid @RequestBody DefinirTomVocalistaRequest request) {
        return MusicaResponse.de(servico.definirTom(id, ministeriadoId, Tom.de(request.tom())));
    }

    @Operation(summary = "Remove o tom de um vocalista")
    @DeleteMapping("/{id}/tons/{ministeriadoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removerTom(@PathVariable Long id, @PathVariable Long ministeriadoId) {
        servico.removerTom(id, ministeriadoId);
    }
}
