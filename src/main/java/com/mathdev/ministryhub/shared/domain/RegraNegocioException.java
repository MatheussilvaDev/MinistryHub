package com.mathdev.ministryhub.shared.domain;

/** A operação viola uma regra de negócio (duplicidade, estado inválido...). Vira HTTP 409. */
public class RegraNegocioException extends RuntimeException {

    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
