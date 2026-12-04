package com.mathdev.ministryhub.repertorio.application;

import java.util.Collection;
import java.util.Set;

/**
 * Diz quais músicas estão em alguma escala, para decidir se podem ser excluídas.
 *
 * <p>É uma porta, como o {@code VinculoEscalaVerificador} da etapa 5: quem sabe das escalas é
 * o módulo {@code escala}, que a implementa ({@code MusicaUsoVerificadorPorEscala}). Assim
 * {@code repertorio} não depende de {@code escala}. Recebe vários ids de uma vez para a listagem
 * responder com uma consulta só.
 */
public interface MusicaUsoVerificador {

    /** Os ids, entre os informados, de músicas que estão em alguma escala. */
    Set<Long> emEscala(Collection<Long> musicaIds);
}
