package com.mathdev.ministryhub.escala.application;

import java.util.List;

import com.mathdev.ministryhub.escala.domain.Aviso;
import com.mathdev.ministryhub.escala.domain.Escala;

/**
 * A escala como o serviço devolve: a entidade, com integrantes e músicas já carregados, os
 * avisos e se ela já foi realizada. Avisos e {@code realizada} são calculados na hora, nunca
 * gravados.
 */
public record EscalaDetalhe(Escala escala, List<Aviso> avisos, boolean realizada) {
}
