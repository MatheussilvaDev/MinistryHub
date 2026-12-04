package com.mathdev.ministryhub.repertorio.application;

/**
 * Diz se um momento litúrgico está em alguma escala, para decidir se pode ser excluído. O uso
 * pelas próprias músicas o {@link MomentoLiturgicoService} confere direto.
 *
 * <p>Porta, como {@link MusicaUsoVerificador}: quem sabe das escalas é o módulo {@code escala},
 * que a implementa. Assim {@code repertorio} não depende de {@code escala}.
 */
public interface MomentoUsoVerificador {

    boolean emEscala(Long momentoId);
}
