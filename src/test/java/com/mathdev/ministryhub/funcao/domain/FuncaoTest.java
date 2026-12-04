package com.mathdev.ministryhub.funcao.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FuncaoTest {

    @Test
    void criarNasceAtivaComONomeSemEspacosNasPontas() {
        Funcao funcao = Funcao.criar("  Violão  ", TipoFuncao.INSTRUMENTO);

        assertThat(funcao.getNome()).isEqualTo("Violão");
        assertThat(funcao.getTipo()).isEqualTo(TipoFuncao.INSTRUMENTO);
        assertThat(funcao.isAtiva()).isTrue();
    }

    @Test
    void nomeAceitaOsLimitesDe2E60Caracteres() {
        assertThat(Funcao.criar("ab", TipoFuncao.OUTRO).getNome()).hasSize(2);
        assertThat(Funcao.criar("a".repeat(60), TipoFuncao.OUTRO).getNome()).hasSize(60);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "a", " a "})
    void criarComNomeCurtoDemaisFalha(String nome) {
        assertThatThrownBy(() -> Funcao.criar(nome, TipoFuncao.VOZ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nome da função deve ter entre 2 e 60 caracteres.");
    }

    @Test
    void criarComNomeLongoDemaisFalha() {
        assertThatThrownBy(() -> Funcao.criar("a".repeat(61), TipoFuncao.VOZ))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void criarSemNomeOuSemTipoFalha() {
        assertThatThrownBy(() -> Funcao.criar(null, TipoFuncao.VOZ)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Funcao.criar("Voz", null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void alterarTrocaNomeETipo() {
        Funcao funcao = Funcao.criar("Som", TipoFuncao.INSTRUMENTO);

        funcao.alterar(" Mesa de som ", TipoFuncao.OUTRO);

        assertThat(funcao.getNome()).isEqualTo("Mesa de som");
        assertThat(funcao.getTipo()).isEqualTo(TipoFuncao.OUTRO);
    }

    @Test
    void alterarComNomeInvalidoFalhaENaoMudaNada() {
        Funcao funcao = Funcao.criar("Som", TipoFuncao.INSTRUMENTO);

        assertThatThrownBy(() -> funcao.alterar("a", TipoFuncao.OUTRO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(funcao.getNome()).isEqualTo("Som");
        assertThat(funcao.getTipo()).isEqualTo(TipoFuncao.INSTRUMENTO);
    }

    @Test
    void alterarSemTipoFalhaENaoMudaONome() {
        Funcao funcao = Funcao.criar("Som", TipoFuncao.INSTRUMENTO);

        assertThatThrownBy(() -> funcao.alterar("Mesa de som", null)).isInstanceOf(NullPointerException.class);
        assertThat(funcao.getNome()).isEqualTo("Som");
    }

    @Test
    void desativarEAtivarSaoIdempotentes() {
        Funcao funcao = Funcao.criar("Voz", TipoFuncao.VOZ);

        funcao.desativar();
        funcao.desativar();
        assertThat(funcao.isAtiva()).isFalse();

        funcao.ativar();
        funcao.ativar();
        assertThat(funcao.isAtiva()).isTrue();
    }

    @Test
    void funcoesPadraoSaoAsSeisDaSpecTodasAtivas() {
        assertThat(FuncoesPadrao.novas())
                .extracting(Funcao::getNome, Funcao::getTipo, Funcao::isAtiva)
                .containsExactly(
                        tuple("Voz", TipoFuncao.VOZ, true),
                        tuple("Violão", TipoFuncao.INSTRUMENTO, true),
                        tuple("Teclado", TipoFuncao.INSTRUMENTO, true),
                        tuple("Baixo", TipoFuncao.INSTRUMENTO, true),
                        tuple("Bateria", TipoFuncao.INSTRUMENTO, true),
                        tuple("Guitarra", TipoFuncao.INSTRUMENTO, true));
    }
}
