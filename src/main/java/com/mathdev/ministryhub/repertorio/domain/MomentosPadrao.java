package com.mathdev.ministryhub.repertorio.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Momentos litúrgicos com que todo ministério novo começa, com a {@code ordem} na sequência da
 * celebração (1, 2, 3...). Depois de criados, são momentos como os outros: o ministério pode
 * renomear, desativar, excluir e criar outros.
 */
public final class MomentosPadrao {

    static final List<String> NOMES = List.of(
            "Entrada",
            "Ato Penitencial",
            "Glória",
            "Salmo",
            "Aclamação",
            "Ofertório",
            "Santo",
            "Cordeiro",
            "Comunhão",
            "Ação de Graças",
            "Final",
            "Louvor",
            "Adoração");

    private MomentosPadrao() {
    }

    /** Instâncias novas a cada chamada, prontas para gravar. */
    public static List<MomentoLiturgico> novos() {
        List<MomentoLiturgico> momentos = new ArrayList<>();
        for (int i = 0; i < NOMES.size(); i++) {
            momentos.add(MomentoLiturgico.criar(NOMES.get(i), i + 1));
        }
        return momentos;
    }
}
