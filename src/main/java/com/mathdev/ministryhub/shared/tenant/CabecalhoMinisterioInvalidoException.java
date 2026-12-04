package com.mathdev.ministryhub.shared.tenant;

/** O cabeçalho {@code X-Ministerio-Id} está ausente ou não é um id válido. Vira HTTP 400. */
public class CabecalhoMinisterioInvalidoException extends RuntimeException {

    public CabecalhoMinisterioInvalidoException(String mensagem) {
        super(mensagem);
    }
}
