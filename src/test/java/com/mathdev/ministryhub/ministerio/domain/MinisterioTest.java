package com.mathdev.ministryhub.ministerio.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MinisterioTest {

    @Test
    void criarNasceAtivoComONomeSemEspacosNasPontas() {
        Ministerio ministerio = Ministerio.criar("  Ministério Maranathá  ");

        assertThat(ministerio.getNome()).isEqualTo("Ministério Maranathá");
        assertThat(ministerio.getStatus()).isEqualTo(StatusMinisterio.ATIVO);
        assertThat(ministerio.isAtivo()).isTrue();
    }

    @Test
    void nomeAceitaOsLimitesDe2E120Caracteres() {
        assertThat(Ministerio.criar("ab").getNome()).hasSize(2);
        assertThat(Ministerio.criar("a".repeat(120)).getNome()).hasSize(120);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "a", " a "})
    void criarComNomeCurtoDemaisFalha(String nome) {
        assertThatThrownBy(() -> Ministerio.criar(nome))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nome do ministério deve ter entre 2 e 120 caracteres.");
    }

    @Test
    void criarComNomeNuloFalha() {
        assertThatThrownBy(() -> Ministerio.criar(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void renomearTrocaONome() {
        Ministerio ministerio = Ministerio.criar("Ministério de Música");

        ministerio.renomear(" Maranathá ");

        assertThat(ministerio.getNome()).isEqualTo("Maranathá");
    }

    @Test
    void renomearComNomeInvalidoFalhaEMantemONomeAnterior() {
        Ministerio ministerio = Ministerio.criar("Ministério de Música");

        assertThatThrownBy(() -> ministerio.renomear("a".repeat(121)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(ministerio.getNome()).isEqualTo("Ministério de Música");
    }

    @Test
    void inativarEAtivarSaoIdempotentes() {
        Ministerio ministerio = Ministerio.criar("Ministério de Música");

        ministerio.inativar();
        ministerio.inativar();
        assertThat(ministerio.getStatus()).isEqualTo(StatusMinisterio.INATIVO);
        assertThat(ministerio.isAtivo()).isFalse();

        ministerio.ativar();
        ministerio.ativar();
        assertThat(ministerio.getStatus()).isEqualTo(StatusMinisterio.ATIVO);
        assertThat(ministerio.isAtivo()).isTrue();
    }
}
