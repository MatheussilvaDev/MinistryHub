package com.mathdev.ministryhub.funcao.domain;

import java.util.List;

/**
 * Funções com que todo ministério novo começa. Depois de criadas, são funções como as outras:
 * o ministério pode renomear, desativar ou excluir.
 */
public final class FuncoesPadrao {

    private FuncoesPadrao() {
    }

    /** Instâncias novas a cada chamada, prontas para gravar. */
    public static List<Funcao> novas() {
        return List.of(
                Funcao.criar("Voz", TipoFuncao.VOZ),
                Funcao.criar("Violão", TipoFuncao.INSTRUMENTO),
                Funcao.criar("Teclado", TipoFuncao.INSTRUMENTO),
                Funcao.criar("Baixo", TipoFuncao.INSTRUMENTO),
                Funcao.criar("Bateria", TipoFuncao.INSTRUMENTO),
                Funcao.criar("Guitarra", TipoFuncao.INSTRUMENTO));
    }
}
