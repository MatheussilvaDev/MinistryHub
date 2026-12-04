package com.mathdev.ministryhub.ministeriado.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PessoaTest {

    @Test
    void normalizarEmailTiraEspacosEPoeEmMinusculas() {
        assertThat(Pessoa.normalizarEmail("  Maria.Silva@GMAIL.com ")).isEqualTo("maria.silva@gmail.com");
    }

    @Test
    void criarGuardaNomeLimpoEEmailNormalizado() {
        Pessoa pessoa = Pessoa.criar("  Maria Silva ", " MARIA@Exemplo.com");

        assertThat(pessoa.getNome()).isEqualTo("Maria Silva");
        assertThat(pessoa.getEmail()).isEqualTo("maria@exemplo.com");
    }

    @Test
    void nomeCurtoDemaisERecusado() {
        assertThatThrownBy(() -> Pessoa.criar(" a ", "a@exemplo.com"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void emailSemArrobaERecusado() {
        assertThatThrownBy(() -> Pessoa.criar("Maria", "maria.exemplo.com"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void dadosDiferentesDeComparaDepoisDeLimpar() {
        Pessoa pessoa = Pessoa.criar("Maria Silva", "maria@exemplo.com");

        assertThat(pessoa.dadosDiferentesDe(" Maria Silva ", " MARIA@exemplo.com ")).isFalse();
        assertThat(pessoa.dadosDiferentesDe("Maria S.", "maria@exemplo.com")).isTrue();
        assertThat(pessoa.dadosDiferentesDe("Maria Silva", "outra@exemplo.com")).isTrue();
    }

    @Test
    void alterarDadosInvalidosNaoMudaNada() {
        Pessoa pessoa = Pessoa.criar("Maria Silva", "maria@exemplo.com");

        assertThatThrownBy(() -> pessoa.alterarDados("Maria Souza", "sem-arroba"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(pessoa.getNome()).isEqualTo("Maria Silva");
        assertThat(pessoa.getEmail()).isEqualTo("maria@exemplo.com");
    }
}
