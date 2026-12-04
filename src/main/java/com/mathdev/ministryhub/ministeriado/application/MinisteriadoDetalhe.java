package com.mathdev.ministryhub.ministeriado.application;

import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;

/**
 * O ministeriado como o serviço devolve: a entidade, com pessoa e funções já carregadas, e se
 * ele pode ser excluído agora (calculado na hora, nunca gravado).
 */
public record MinisteriadoDetalhe(Ministeriado ministeriado, boolean podeExcluir) {
}
