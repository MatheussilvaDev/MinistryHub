package com.mathdev.ministryhub.shared.domain;

/** O recurso pedido não existe (ou não pertence ao ministério da requisição). Vira HTTP 404. */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
