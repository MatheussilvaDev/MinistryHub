package com.mathdev.ministryhub.ministeriado.application;

import java.util.Collection;
import java.util.Set;

/**
 * Diz quais ministeriados estão em alguma escala, para decidir se podem ser excluídos.
 *
 * <p>É uma porta, como o {@code FuncaoUsoVerificador} da etapa 4: quem sabe das escalas é o
 * módulo {@code escala}, que a implementa ({@code VinculoEscalaVerificadorPorEscala}). Assim
 * {@code ministeriado} não depende de {@code escala}. Recebe vários ids de uma vez para a
 * listagem responder com uma consulta só, e não uma por linha.
 */
public interface VinculoEscalaVerificador {

    /** Os ids, entre os informados, de ministeriados que estão em alguma escala. */
    Set<Long> comEscala(Collection<Long> ministeriadoIds);
}
