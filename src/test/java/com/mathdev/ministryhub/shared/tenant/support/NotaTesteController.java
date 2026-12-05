package com.mathdev.ministryhub.shared.tenant.support;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;

/**
 * API só de teste sobre {@link NotaTeste}. Por ser código de teste, fala direto com o
 * repositório; nas features reais isso passa por um serviço.
 *
 * <p>{@code /test/notas} é uma rota por ministério. {@code /ministerios/test/notas} é uma rota
 * global que lê a mesma entidade, para provar que uma rota global não enxerga dados de ministério.
 */
@RestController
public class NotaTesteController {

    private final NotaTesteRepository repositorio;

    public NotaTesteController(NotaTesteRepository repositorio) {
        this.repositorio = repositorio;
    }

    /** Corpo de adoracao: não tem {@code ministerioId}. */
    public record SalvarNotaTesteRequest(String texto) {
    }

    public record NotaTesteResponse(Long id, String texto) {

        static NotaTesteResponse de(NotaTeste nota) {
            return new NotaTesteResponse(nota.getId(), nota.getTexto());
        }
    }

    @PostMapping("/test/notas")
    @ResponseStatus(HttpStatus.CREATED)
    NotaTesteResponse criar(@RequestBody SalvarNotaTesteRequest request) {
        return NotaTesteResponse.de(repositorio.save(new NotaTeste(request.texto())));
    }

    @GetMapping("/test/notas")
    List<NotaTesteResponse> listar() {
        return repositorio.findAll().stream().map(NotaTesteResponse::de).toList();
    }

    @GetMapping("/test/notas/{id}")
    NotaTesteResponse buscar(@PathVariable Long id) {
        return NotaTesteResponse.de(buscarOu404(id));
    }

    @PutMapping("/test/notas/{id}")
    NotaTesteResponse alterar(@PathVariable Long id, @RequestBody SalvarNotaTesteRequest request) {
        NotaTeste nota = buscarOu404(id);
        nota.alterarTexto(request.texto());
        return NotaTesteResponse.de(repositorio.save(nota));
    }

    @GetMapping("/ministerios/test/notas")
    List<NotaTesteResponse> listarEmRotaGlobal() {
        return listar();
    }

    private NotaTeste buscarOu404(Long id) {
        return repositorio.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Nota " + id + " não encontrada."));
    }
}
