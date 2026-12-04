package com.mathdev.ministryhub.escala.api;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;
import org.springframework.format.annotation.DateTimeFormat;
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

import com.mathdev.ministryhub.escala.application.EscalaDetalhe;
import com.mathdev.ministryhub.escala.application.EscalaService;
import com.mathdev.ministryhub.escala.domain.StatusEscala;
import com.mathdev.ministryhub.shared.api.PaginaResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Rotas por ministério: exigem o cabeçalho {@code X-Ministerio-Id} (ver {@code TenantFilter}).
 * Escrita em ministério inativo recebe 409 no próprio filtro, antes de chegar aqui.
 *
 * <p>As rotas que mexem em integrantes, músicas, status e confirmação devolvem a escala inteira,
 * com os avisos recalculados, para o cliente não precisar de um {@code GET} a mais. A exceção é
 * a remoção de integrante, que segue o padrão de {@code DELETE}: 204, sem corpo.
 */
@Tag(name = "Escalas", description = "Quem serve, em que função e o que se canta em cada celebração, com "
        + "avisos de conflito e lacunas.")
@RestController
@RequestMapping("/escalas")
public class EscalaController {

    static final int TAMANHO_PADRAO = 20;
    static final int TAMANHO_MAXIMO = 100;
    static final int MUSICAS_MAXIMO = 50;

    private final EscalaService servico;

    public EscalaController(EscalaService servico) {
        this.servico = servico;
    }

    /**
     * Filtros opcionais e combináveis. {@code de} e {@code ate} são datas ({@code 2026-12-07}),
     * no fuso do ministério; sem {@code de}, a partir de hoje. Ordenado por início.
     * {@code page} começa em 0; {@code size} fora de 1 a 100 dá 400.
     */
    @Operation(
            summary = "Lista as escalas",
            description = "Sem integrantes, músicas nem avisos: eles vêm em GET /escalas/{id}. Ordenado por início.",
            parameters = {
                @Parameter(name = "de", description = "Data inicial (2026-12-07), no fuso do ministério. "
                        + "Sem ela, a partir de hoje."),
                @Parameter(name = "ate", description = "Data final, inclusive."),
                @Parameter(name = "status", description = "RASCUNHO, PUBLICADA ou CANCELADA."),
                @Parameter(name = "ministeriadoId", description = "Só escalas em que este ministeriado está."),
                @Parameter(name = "page", description = "Página, começando em 0."),
                @Parameter(name = "size", description = "Itens por página, de 1 a 100 (padrão 20).")})
    @GetMapping
    PaginaResponse<EscalaResumoResponse> listar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate ate,
            @RequestParam(required = false) @Nullable StatusEscala status,
            @RequestParam(required = false) @Nullable Long ministeriadoId,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Deve ser maior ou igual a {value}.") int page,
            @RequestParam(defaultValue = "" + TAMANHO_PADRAO)
            @Min(value = 1, message = "Deve ser maior ou igual a {value}.")
            @Max(value = TAMANHO_MAXIMO, message = "Deve ser menor ou igual a {value}.") int size) {

        return PaginaResponse.de(
                servico.listar(de, ate, status, ministeriadoId, page, size), EscalaResumoResponse::de);
    }

    @Operation(
            summary = "Busca uma escala",
            description = "A escala inteira, com integrantes, músicas e os avisos calculados na hora.")
    @GetMapping("/{id}")
    EscalaResponse buscar(@PathVariable Long id) {
        return EscalaResponse.de(servico.buscar(id));
    }

    @Operation(
            summary = "Cria uma escala",
            description = "Nasce em RASCUNHO, sem integrantes nem músicas. Fim depois do início e duração "
                    + "de até 24 horas.")
    @ApiResponse(responseCode = "201", description = "Escala criada; o Location aponta para ela.")
    @PostMapping
    ResponseEntity<EscalaResponse> criar(@Valid @RequestBody SalvarEscalaRequest request) {
        EscalaDetalhe criada = servico.criar(request.paraDados());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criada.escala().getId())
                .toUri();
        return ResponseEntity.created(location).body(EscalaResponse.de(criada));
    }

    @Operation(
            summary = "Altera os dados de uma escala",
            description = "Escala já realizada só aceita mudança nas observações; cancelada não muda.")
    @PutMapping("/{id}")
    EscalaResponse alterar(@PathVariable Long id, @Valid @RequestBody SalvarEscalaRequest request) {
        return EscalaResponse.de(servico.alterar(id, request.paraDados()));
    }

    @Operation(
            summary = "Exclui uma escala",
            description = "Só rascunho é excluído; escala publicada é cancelada (409).")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void excluir(@PathVariable Long id) {
        servico.excluir(id);
    }

    @Operation(
            summary = "Publica uma escala",
            description = "Exige pelo menos um integrante (409).")
    @PostMapping("/{id}/publicar")
    EscalaResponse publicar(@PathVariable Long id) {
        return EscalaResponse.de(servico.publicar(id));
    }

    @Operation(
            summary = "Cancela uma escala publicada",
            description = "Rascunho não é cancelado, é excluído (409).")
    @PostMapping("/{id}/cancelar")
    EscalaResponse cancelar(@PathVariable Long id) {
        return EscalaResponse.de(servico.cancelar(id));
    }

    @Operation(
            summary = "Adiciona um integrante",
            description = "O ministeriado precisa estar ativo, e as funções precisam ser dele e estar "
                    + "ativas. Uma pessoa aparece uma vez por escala.")
    @PostMapping("/{id}/integrantes")
    EscalaResponse adicionarIntegrante(@PathVariable Long id, @Valid @RequestBody AdicionarIntegranteRequest request) {
        return EscalaResponse.de(servico.adicionarIntegrante(id, request.ministeriadoId(), request.funcaoIds()));
    }

    @Operation(
            summary = "Troca as funções de um integrante",
            description = "Substitui a lista inteira de funções.")
    @PutMapping("/{id}/integrantes/{integranteId}")
    EscalaResponse alterarIntegrante(
            @PathVariable Long id, @PathVariable Long integranteId,
            @Valid @RequestBody AlterarIntegranteRequest request) {
        return EscalaResponse.de(servico.alterarIntegrante(id, integranteId, request.funcaoIds()));
    }

    @Operation(
            summary = "Remove um integrante",
            description = "Quem é vocalista de alguma música da escala não sai (409): troque o vocalista antes.")
    @DeleteMapping("/{id}/integrantes/{integranteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removerIntegrante(@PathVariable Long id, @PathVariable Long integranteId) {
        servico.removerIntegrante(id, integranteId);
    }

    @Operation(
            summary = "Registra a confirmação de presença",
            description = "Registrada pelo coordenador até existir login. O motivo só é guardado na recusa. "
                    + "Funciona também em escala já realizada.")
    @PatchMapping("/{id}/integrantes/{integranteId}/confirmacao")
    EscalaResponse registrarConfirmacao(
            @PathVariable Long id, @PathVariable Long integranteId,
            @Valid @RequestBody RegistrarConfirmacaoRequest request) {
        return EscalaResponse.de(servico.registrarConfirmacao(id, integranteId, request.status(), request.motivo()));
    }

    /**
     * Substitui a lista inteira de músicas; a posição na lista é a ordem. Lista vazia tira todas.
     * O corpo é uma lista, e não um objeto, por isso a validação é a de parâmetro de método
     * (as anotações nos elementos), e não {@code @Valid} num objeto.
     */
    @Operation(
            summary = "Define as músicas da escala",
            description = "Substitui a lista inteira; a posição na lista é a ordem. Lista vazia tira todas. "
                    + "Sem tom, vale o do vocalista e, sem ele, o original. O vocalista precisa ser "
                    + "integrante com função de voz.")
    @PutMapping("/{id}/musicas")
    EscalaResponse definirMusicas(
            @PathVariable Long id,
            @RequestBody
            @Size(max = MUSICAS_MAXIMO, message = "Informe no máximo {max} músicas.")
            List<@NotNull(message = "Música não pode ser nula.") @Valid MusicaDaEscalaRequest> musicas) {
        return EscalaResponse.de(servico.definirMusicas(
                id, musicas.stream().map(MusicaDaEscalaRequest::paraSolicitada).toList()));
    }
}
