package com.mathdev.ministryhub.ministeriado.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.funcao.domain.TipoFuncao;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

class MinisteriadoTest {

    private static final LocalDate ENTRADA = LocalDate.of(2026, 3, 1);

    private final Pessoa maria = Pessoa.criar("Maria", "maria@exemplo.com");
    private final Funcao voz = Funcao.criar("Voz", TipoFuncao.VOZ);
    private final Funcao violao = Funcao.criar("Violão", TipoFuncao.INSTRUMENTO);
    private final Funcao teclado = Funcao.criar("Teclado", TipoFuncao.INSTRUMENTO);

    @Test
    void criarNasceAtivoComAsFuncoes() {
        Ministeriado ministeriado = Ministeriado.criar(maria, ENTRADA, "  Só aos domingos ",
                List.of(servo(voz), new FuncaoAtribuida(violao, TipoMinisteriado.PREPARACAO)));

        assertThat(ministeriado.getStatus()).isEqualTo(StatusMinisteriado.ATIVO);
        assertThat(ministeriado.getObservacoes()).isEqualTo("Só aos domingos");
        assertThat(ministeriado.getFuncoes())
                .extracting(MinisteriadoFuncao::getFuncao, MinisteriadoFuncao::getTipoMinisteriado)
                .containsExactly(
                        tuple(voz, TipoMinisteriado.SERVO),
                        tuple(violao, TipoMinisteriado.PREPARACAO));
    }

    @Test
    void semFuncaoERecusado() {
        assertThatThrownBy(() -> Ministeriado.criar(maria, ENTRADA, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("O ministeriado precisa de pelo menos uma função.");
    }

    @Test
    void funcaoRepetidaERecusada() {
        assertThatThrownBy(() -> Ministeriado.criar(maria, ENTRADA, null, List.of(servo(voz), servo(voz))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A mesma função foi informada mais de uma vez.");
    }

    @Test
    void funcaoDesativadaNaoEntraEmCadastroNovo() {
        violao.desativar();

        assertThatThrownBy(() -> Ministeriado.criar(maria, ENTRADA, null, List.of(servo(voz), servo(violao))))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("A função Violão está desativada e não pode ser atribuída.");
    }

    @Test
    void substituirFuncoesTrocaAListaInteira() {
        Ministeriado ministeriado = Ministeriado.criar(maria, ENTRADA, null, List.of(servo(voz), servo(violao)));
        MinisteriadoFuncao vinculoDaVoz = ministeriado.getFuncoes().getFirst();

        ministeriado.substituirFuncoes(
                List.of(new FuncaoAtribuida(voz, TipoMinisteriado.PREPARACAO), servo(teclado)));

        assertThat(ministeriado.getFuncoes()).extracting(MinisteriadoFuncao::getFuncao).containsExactly(voz, teclado);
        assertThat(ministeriado.getFuncoes().getFirst())
                .as("o vínculo que continua é o mesmo objeto, só com o tipo novo")
                .isSameAs(vinculoDaVoz)
                .extracting(MinisteriadoFuncao::getTipoMinisteriado).isEqualTo(TipoMinisteriado.PREPARACAO);
    }

    @Test
    void vinculoExistenteComFuncaoDesativadaContinua() {
        Ministeriado ministeriado = Ministeriado.criar(maria, ENTRADA, null, List.of(servo(voz), servo(violao)));
        violao.desativar();

        ministeriado.substituirFuncoes(List.of(servo(violao)));

        assertThat(ministeriado.getFuncoes()).extracting(MinisteriadoFuncao::getFuncao).containsExactly(violao);
    }

    @Test
    void funcaoDesativadaNovaNaListaNaoMudaNada() {
        Ministeriado ministeriado = Ministeriado.criar(maria, ENTRADA, null, List.of(servo(voz)));
        teclado.desativar();

        assertThatThrownBy(() -> ministeriado.substituirFuncoes(List.of(servo(violao), servo(teclado))))
                .isInstanceOf(RegraNegocioException.class);
        assertThat(ministeriado.getFuncoes()).extracting(MinisteriadoFuncao::getFuncao).containsExactly(voz);
    }

    @Test
    void inativarEReativarMantemAsFuncoes() {
        Ministeriado ministeriado = Ministeriado.criar(maria, ENTRADA, null, List.of(servo(voz)));

        ministeriado.inativar();
        assertThat(ministeriado.isAtivo()).isFalse();
        ministeriado.ativar();

        assertThat(ministeriado.isAtivo()).isTrue();
        assertThat(ministeriado.getFuncoes()).extracting(MinisteriadoFuncao::getFuncao).containsExactly(voz);
    }

    @Test
    void observacoesEmBrancoViramNuloEAcimaDoLimiteSaoRecusadas() {
        Ministeriado ministeriado = Ministeriado.criar(maria, ENTRADA, "   ", List.of(servo(voz)));
        assertThat(ministeriado.getObservacoes()).isNull();

        assertThatThrownBy(() -> ministeriado.alterarDados(ENTRADA, "x".repeat(501)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void listaDeFuncoesNaoEAlteradaPorFora() {
        Ministeriado ministeriado = Ministeriado.criar(maria, ENTRADA, null, List.of(servo(voz)));

        assertThatThrownBy(() -> ministeriado.getFuncoes().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    private static FuncaoAtribuida servo(Funcao funcao) {
        return new FuncaoAtribuida(funcao, TipoMinisteriado.SERVO);
    }
}
