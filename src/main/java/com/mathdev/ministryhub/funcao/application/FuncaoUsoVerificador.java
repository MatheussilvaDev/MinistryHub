package com.mathdev.ministryhub.funcao.application;

/**
 * Diz se uma função está em uso, para decidir se ela pode ser excluída.
 *
 * <p>É uma porta: quem sabe onde a função é usada são os outros módulos. Na etapa 5, o módulo
 * {@code ministeriado} implementa com uma consulta {@code exists} em {@code ministeriado_funcao},
 * e a implementação temporária ({@link FuncaoUsoVerificadorTemporario}) sai. Assim
 * {@code funcao} não depende de {@code ministeriado}.
 */
public interface FuncaoUsoVerificador {

    boolean emUso(Long funcaoId);
}
