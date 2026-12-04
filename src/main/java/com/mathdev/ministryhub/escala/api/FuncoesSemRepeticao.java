package com.mathdev.ministryhub.escala.api;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** A regra "a mesma função não aparece duas vezes", usada pelos dois corpos de integrante. */
final class FuncoesSemRepeticao {

    private FuncoesSemRepeticao() {
    }

    /** Lista ausente ou itens nulos ficam com as outras validações. */
    static boolean valida(List<Long> funcaoIds) {
        if (funcaoIds == null) {
            return true;
        }
        Set<Long> vistas = new HashSet<>();
        return funcaoIds.stream().filter(Objects::nonNull).allMatch(vistas::add);
    }
}
