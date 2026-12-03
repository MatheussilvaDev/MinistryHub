package com.mathdev.ministryhub.infra;

import org.springframework.boot.webmvc.autoconfigure.WebMvcProperties;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import java.net.URI;

public enum ProblemType {

    NOT_FOUND("not_found", "Registro não encontrado", HttpStatus.NOT_FOUND),
    CONFLICT("resource-already-exists", "Registro duplicado", HttpStatus.CONFLICT),
    VALIDATION("validation-error", "Erro de validação", HttpStatus.BAD_REQUEST);

    private final URI uri;
    private final String title;
    private final HttpStatus status;

    private final String BASE = "http://ministryhub.com/problems/";

    ProblemType(String uri, String title, HttpStatus status){
        this.uri = URI.create(BASE + uri);
        this.title = title;
        this.status = status;
    }

    public ProblemDetail toProblem(String detail){
        ProblemDetail problemDetail = ProblemDetail.forStatus(NOT_FOUND.status);
        problemDetail.setType(uri);
        problemDetail.setTitle(title);
        problemDetail.setDetail(detail);

        return problemDetail;
    }

    public ProblemDetail toProblem(){
        ProblemDetail problemDetail = ProblemDetail.forStatus(NOT_FOUND.status);
        problemDetail.setType(uri);
        problemDetail.setTitle(title);

        return problemDetail;
    }

}

