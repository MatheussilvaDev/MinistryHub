package com.mathdev.ministryhub.repertorio.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Temas com que todo ministério novo começa, com a {@code ordem} da lista (1, 2, 3...). Depois
 * de criados, são temas como os outros: o ministério pode renomear, desativar, excluir e criar
 * outros. Ministérios criados antes da troca de momentos por temas mantêm os 13 momentos
 * litúrgicos de antes (ver docs/specs/ajustes-mvp1.md).
 */
public final class TemasPadrao {

    static final List<String> NOMES = List.of(
            "Adoração",
            "Cura e Libertação",
            "Avivamento",
            "Espírito Santo",
            "Conversão",
            "Missão/Envio",
            "Perdão/Misericórdia",
            "Marianas");

    private TemasPadrao() {
    }

    /** Instâncias novas a cada chamada, prontas para gravar. */
    public static List<Tema> novos() {
        List<Tema> temas = new ArrayList<>();
        for (int i = 0; i < NOMES.size(); i++) {
            temas.add(Tema.criar(NOMES.get(i), i + 1));
        }
        return temas;
    }
}
