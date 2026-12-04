package com.mathdev.ministryhub.repertorio.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

class TomTest {

    @ParameterizedTest
    @ValueSource(strings = {"C", "D", "E", "F", "G", "A", "B", "C#", "Db", "Bb", "Am", "F#m", "Ebm"})
    void aceitaNotaComAcidenteEMenorOpcionais(String valor) {
        assertThat(Tom.de(valor).valor()).isEqualTo(valor);
    }

    @ParameterizedTest
    @CsvSource({
            "c#m, C#m",
            "' D ', D",
            "C#M, C#m",
            "bb, Bb",
            "'E b m', Ebm",
            "DBM, Dbm"})
    void normalizaEspacosEMaiusculas(String digitado, String esperado) {
        assertThat(Tom.de(digitado).valor()).isEqualTo(esperado);
    }

    @ParameterizedTest
    @ValueSource(strings = {"H", "C##", "Cb#", "Cmm", "m", "", " ", "C7", "Do", "C# m7"})
    void recusaTomInvalido(String valor) {
        assertThatThrownBy(() -> Tom.de(valor)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void naoConverteEnarmonicos() {
        assertThat(Tom.de("C#")).isNotEqualTo(Tom.de("Db"));
    }

    @Test
    void doisTonsComOMesmoTextoSaoIguais() {
        assertThat(Tom.de("f#m")).isEqualTo(new Tom("F#m"));
    }

    @Test
    void construtorNaoNormaliza() {
        assertThatThrownBy(() -> new Tom("c")).isInstanceOf(IllegalArgumentException.class);
    }
}
