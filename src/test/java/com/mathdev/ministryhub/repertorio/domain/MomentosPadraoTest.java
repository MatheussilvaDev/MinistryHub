package com.mathdev.ministryhub.repertorio.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class MomentosPadraoTest {

    @Test
    void trezeMomentosAtivosComAOrdemDaCelebracao() {
        List<MomentoLiturgico> momentos = MomentosPadrao.novos();

        assertThat(momentos).extracting(MomentoLiturgico::getNome).containsExactlyElementsOf(MomentosPadrao.NOMES);
        assertThat(momentos).extracting(MomentoLiturgico::getOrdem)
                .containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13);
        assertThat(momentos).allMatch(MomentoLiturgico::isAtivo);
    }

    @Test
    void cadaChamadaDevolveInstanciasNovas() {
        assertThat(MomentosPadrao.novos().getFirst()).isNotSameAs(MomentosPadrao.novos().getFirst());
    }
}
