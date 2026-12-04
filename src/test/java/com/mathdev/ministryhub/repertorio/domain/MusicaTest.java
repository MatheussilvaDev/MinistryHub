package com.mathdev.ministryhub.repertorio.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.funcao.domain.TipoFuncao;
import com.mathdev.ministryhub.ministeriado.domain.FuncaoAtribuida;
import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.ministeriado.domain.Pessoa;
import com.mathdev.ministryhub.ministeriado.domain.TipoMinisteriado;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

class MusicaTest {

    private final Tema adoracao = comId(Tema.criar("Adoração", 1), 1L);
    private final Tema conversao = comId(Tema.criar("Conversão", 9), 2L);

    @Test
    void criarLimpaOsTextosEDeixaOpcionaisEmBrancoComoNulos() {
        Musica musica = Musica.criar(
                new DadosMusica("  Ruah ", "   ", Tom.de("D"), " https://exemplo.com/ruah ", "", "  "),
                List.of(adoracao));

        assertThat(musica.getTitulo()).isEqualTo("Ruah");
        assertThat(musica.getArtista()).isNull();
        assertThat(musica.getLinkCifra()).isEqualTo("https://exemplo.com/ruah");
        assertThat(musica.getLinkReferencia()).isNull();
        assertThat(musica.getObservacoes()).isNull();
        assertThat(musica.isAtiva()).isTrue();
        assertThat(musica.getTemas()).containsExactly(adoracao);
    }

    @Test
    void linkQueNaoEHttpEErroDeProgramacao() {
        assertThatThrownBy(() -> Musica.criar(dados("Ruah", "ftp://exemplo.com"), List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Link de cifra deve ser uma URL http ou https.");
    }

    @Test
    void temaDesativadoNaoEntraEmVinculoNovo() {
        conversao.desativar();

        assertThatThrownBy(() -> Musica.criar(dados("Ruah", null), List.of(adoracao, conversao)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("O tema Conversão está desativado e não pode ser vinculado.");
    }

    @Test
    void temaDesativadoQueJaEstavaNaMusicaContinua() {
        Musica musica = Musica.criar(dados("Ruah", null), List.of(adoracao, conversao));
        conversao.desativar();

        musica.alterar(dados("Ruah (ao vivo)", null), List.of(conversao));

        assertThat(musica.getTitulo()).isEqualTo("Ruah (ao vivo)");
        assertThat(musica.getTemas()).containsExactly(conversao);
    }

    @Test
    void alteracaoRecusadaNaoMudaNada() {
        Musica musica = Musica.criar(dados("Ruah", null), List.of(adoracao));
        conversao.desativar();

        assertThatThrownBy(() -> musica.alterar(dados("Outra", null), List.of(conversao)))
                .isInstanceOf(RegraNegocioException.class);
        assertThat(musica.getTitulo()).isEqualTo("Ruah");
        assertThat(musica.getTemas()).containsExactly(adoracao);
    }

    @Test
    void tomDoVocalistaCriaEDepoisAtualiza() {
        Musica musica = Musica.criar(dados("Ruah", null), List.of());
        Ministeriado maria = vocalista(10L, TipoFuncao.VOZ);

        musica.definirTom(maria, Tom.de("D"));
        musica.definirTom(maria, Tom.de("E"));

        assertThat(musica.getTonsVocalistas()).singleElement()
                .satisfies(tom -> assertThat(tom.getTom()).isEqualTo(Tom.de("E")));
    }

    @Test
    void vocalistaSemFuncaoDeVozDa409() {
        Musica musica = Musica.criar(dados("Ruah", null), List.of());

        assertThatThrownBy(() -> musica.definirTom(vocalista(10L, TipoFuncao.INSTRUMENTO), Tom.de("D")))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Este ministeriado não tem função de voz.");
        assertThat(musica.getTonsVocalistas()).isEmpty();
    }

    @Test
    void vocalistaInativoDa409() {
        Musica musica = Musica.criar(dados("Ruah", null), List.of());
        Ministeriado maria = vocalista(10L, TipoFuncao.VOZ);
        maria.inativar();

        assertThatThrownBy(() -> musica.definirTom(maria, Tom.de("D")))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Ministeriado inativo não pode ter tom definido.");
    }

    @Test
    void removerTomDizSeHavia() {
        Musica musica = Musica.criar(dados("Ruah", null), List.of());
        musica.definirTom(vocalista(10L, TipoFuncao.VOZ), Tom.de("D"));

        assertThat(musica.removerTom(99L)).isFalse();
        assertThat(musica.removerTom(10L)).isTrue();
        assertThat(musica.getTonsVocalistas()).isEmpty();
    }

    private static DadosMusica dados(String titulo, String linkCifra) {
        return new DadosMusica(titulo, null, null, linkCifra, null, null);
    }

    private static Ministeriado vocalista(Long id, TipoFuncao tipo) {
        Funcao funcao = Funcao.criar(tipo == TipoFuncao.VOZ ? "Voz" : "Violão", tipo);
        Ministeriado ministeriado = Ministeriado.criar(Pessoa.criar("Maria", "maria@exemplo.com"),
                LocalDate.of(2026, 3, 1), null, List.of(new FuncaoAtribuida(funcao, TipoMinisteriado.SERVO)));
        return comId(ministeriado, id);
    }

    /** O id é gerado pelo banco; nos testes de unidade, preenchido à mão. */
    private static <T> T comId(T entidade, Long id) {
        ReflectionTestUtils.setField(entidade, "id", id);
        return entidade;
    }
}
