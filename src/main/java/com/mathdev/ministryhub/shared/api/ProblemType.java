package com.mathdev.ministryhub.shared.api;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * Tipos de problema devolvidos pela API no formato RFC 9457 ({@link ProblemDetail}).
 *
 * <p>Cada tipo tem um identificador estável ({@code urn:ministryhub:problem:<codigo>}),
 * um título em português e o status HTTP correspondente. O cliente deve se basear
 * no {@code type}, e não no texto do {@code detail}, para tratar cada erro.
 */
public enum ProblemType {

    VALIDACAO("validacao", "Erro de validação", HttpStatus.BAD_REQUEST),
    REQUISICAO_INVALIDA("requisicao-invalida", "Requisição inválida", HttpStatus.BAD_REQUEST),
    NAO_ENCONTRADO("nao-encontrado", "Recurso não encontrado", HttpStatus.NOT_FOUND),
    CONFLITO("conflito", "Conflito", HttpStatus.CONFLICT),
    ERRO_INTERNO("erro-interno", "Erro interno", HttpStatus.INTERNAL_SERVER_ERROR);

    private static final String PREFIXO = "urn:ministryhub:problem:";

    private final URI type;
    private final String title;
    private final HttpStatus status;

    ProblemType(String codigo, String title, HttpStatus status) {
        this.type = URI.create(PREFIXO + codigo);
        this.title = title;
        this.status = status;
    }

    public URI type() {
        return type;
    }

    public String title() {
        return title;
    }

    public HttpStatus status() {
        return status;
    }

    /** Cria um {@link ProblemDetail} deste tipo, com o status do próprio tipo. */
    public ProblemDetail toProblem(String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        aplicarEm(problem);
        return problem;
    }

    /** Preenche {@code type} e {@code title} de um {@link ProblemDetail} já existente. */
    public void aplicarEm(ProblemDetail problem) {
        problem.setType(type);
        problem.setTitle(title);
    }
}
