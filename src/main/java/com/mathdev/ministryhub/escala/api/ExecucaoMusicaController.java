package com.mathdev.ministryhub.escala.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mathdev.ministryhub.escala.application.EscalaService;
import com.mathdev.ministryhub.shared.api.PaginaResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * {@code GET /musicas/{id}/execucoes}: o histórico da música. A rota fica sob {@code /musicas},
 * onde o cliente a procura, mas o controller mora em {@code escala}, porque o histórico sai das
 * escalas e {@code repertorio} não depende de {@code escala}.
 */
@Tag(name = "Músicas")
@RestController
@RequestMapping("/musicas")
public class ExecucaoMusicaController {

    static final int TAMANHO_PADRAO = 20;
    static final int TAMANHO_MAXIMO = 100;

    private final EscalaService servico;

    public ExecucaoMusicaController(EscalaService servico) {
        this.servico = servico;
    }

    /** Escalas publicadas, já realizadas, com a música; da mais recente para a mais antiga. */
    @Operation(
            summary = "Histórico de uma música",
            description = "Escalas publicadas e já realizadas em que a música foi tocada, da mais recente "
                    + "para a mais antiga.",
            parameters = {
                @Parameter(name = "page", description = "Página, começando em 0."),
                @Parameter(name = "size", description = "Itens por página, de 1 a 100 (padrão 20).")})
    @GetMapping("/{id}/execucoes")
    PaginaResponse<ExecucaoMusicaResponse> listar(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Deve ser maior ou igual a {value}.") int page,
            @RequestParam(defaultValue = "" + TAMANHO_PADRAO)
            @Min(value = 1, message = "Deve ser maior ou igual a {value}.")
            @Max(value = TAMANHO_MAXIMO, message = "Deve ser menor ou igual a {value}.") int size) {

        return PaginaResponse.de(servico.execucoes(id, page, size), ExecucaoMusicaResponse::de);
    }
}
