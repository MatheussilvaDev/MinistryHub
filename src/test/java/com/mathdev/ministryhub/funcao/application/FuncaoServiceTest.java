package com.mathdev.ministryhub.funcao.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.funcao.domain.TipoFuncao;
import com.mathdev.ministryhub.funcao.infra.FuncaoRepository;
import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

/** Regras do serviço com o repositório e o verificador de uso simulados. O banco fica para o FuncaoApiTest. */
@ExtendWith(MockitoExtension.class)
class FuncaoServiceTest {

    @Mock
    private FuncaoRepository repositorio;

    @Mock
    private FuncaoUsoVerificador usoVerificador;

    @InjectMocks
    private FuncaoService servico;

    @Test
    void criarConfereADuplicidadeComONomeJaSemEspacosESalva() {
        when(repositorio.existeComNome("Cajón")).thenReturn(false);
        when(repositorio.save(any(Funcao.class))).thenAnswer(chamada -> chamada.getArgument(0));

        Funcao funcao = servico.criar("  Cajón ", TipoFuncao.INSTRUMENTO);

        assertThat(funcao.getNome()).isEqualTo("Cajón");
        verify(repositorio).save(funcao);
    }

    @Test
    void criarComNomeDuplicadoLanca409ENaoSalva() {
        when(repositorio.existeComNome("Voz")).thenReturn(true);

        assertThatThrownBy(() -> servico.criar(" Voz ", TipoFuncao.VOZ))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Já existe uma função com este nome.");
        verify(repositorio, never()).save(any());
    }

    @Test
    void alterarComNomeDeOutraFuncaoLanca409() {
        Funcao funcao = Funcao.criar("Teclado", TipoFuncao.INSTRUMENTO);
        when(repositorio.findById(7L)).thenReturn(Optional.of(funcao));
        when(repositorio.existeOutraComNome("Voz", 7L)).thenReturn(true);

        assertThatThrownBy(() -> servico.alterar(7L, "Voz", TipoFuncao.VOZ))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Já existe uma função com este nome.");
    }

    @Test
    void alterarComNomeDeOutraFuncaoNaoMexeNaEntidade() {
        Funcao funcao = Funcao.criar("Teclado", TipoFuncao.INSTRUMENTO);
        when(repositorio.findById(7L)).thenReturn(Optional.of(funcao));
        when(repositorio.existeOutraComNome("Voz", 7L)).thenReturn(true);

        assertThatThrownBy(() -> servico.alterar(7L, " Voz ", TipoFuncao.VOZ))
                .isInstanceOf(RegraNegocioException.class);
        assertThat(funcao.getNome()).isEqualTo("Teclado");
        assertThat(funcao.getTipo()).isEqualTo(TipoFuncao.INSTRUMENTO);
    }

    @Test
    void alterarFuncaoInexistenteLanca404() {
        when(repositorio.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servico.alterar(7L, "Voz", TipoFuncao.VOZ))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Função não encontrada.");
    }

    @Test
    void excluirFuncaoEmUsoLanca409ENaoExclui() {
        Funcao funcao = Funcao.criar("Voz", TipoFuncao.VOZ);
        when(repositorio.findById(7L)).thenReturn(Optional.of(funcao));
        when(usoVerificador.emUso(7L)).thenReturn(true);

        assertThatThrownBy(() -> servico.excluir(7L))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Função em uso. Desative-a em vez de excluir.");
        verify(repositorio, never()).delete(any());
    }

    @Test
    void excluirFuncaoSemUsoExcluiEGravaNaHora() {
        Funcao funcao = Funcao.criar("Voz", TipoFuncao.VOZ);
        when(repositorio.findById(7L)).thenReturn(Optional.of(funcao));
        when(usoVerificador.emUso(7L)).thenReturn(false);

        servico.excluir(7L);

        verify(repositorio).delete(funcao);
        verify(repositorio).flush();
    }
}
