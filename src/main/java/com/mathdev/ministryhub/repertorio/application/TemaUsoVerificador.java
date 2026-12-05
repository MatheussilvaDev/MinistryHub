package com.mathdev.ministryhub.repertorio.application;

/**
 * Diz se um tema está em alguma escala, para decidir se pode ser excluído. O uso
 * pelas próprias músicas o {@link TemaService} confere direto.
 *
 * <p>Porta, como {@link MusicaUsoVerificador}: quem sabe das escalas é o módulo {@code escala},
 * que a implementa. Assim {@code repertorio} não depende de {@code escala}.
 */
public interface TemaUsoVerificador {

    boolean emEscala(Long temaId);
}
