package com.mathdev.ministryhub.repertorio.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class TemasPadraoTest {

    @Test
    void oitoTemasAtivosNaOrdemDaLista() {
        List<Tema> temas = TemasPadrao.novos();

        assertThat(temas).extracting(Tema::getNome).containsExactlyElementsOf(TemasPadrao.NOMES);
        assertThat(temas).extracting(Tema::getOrdem)
                .containsExactly(1, 2, 3, 4, 5, 6, 7, 8);
        assertThat(temas).allMatch(Tema::isAtivo);
    }

    @Test
    void cadaChamadaDevolveInstanciasNovas() {
        assertThat(TemasPadrao.novos().getFirst()).isNotSameAs(TemasPadrao.novos().getFirst());
    }
}
