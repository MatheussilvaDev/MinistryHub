package com.mathdev.ministryhub.ministeriado.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.funcao.domain.TipoFuncao;
import com.mathdev.ministryhub.funcao.infra.FuncaoRepository;
import com.mathdev.ministryhub.ministeriado.application.DadosMinisteriado.FuncaoSolicitada;
import com.mathdev.ministryhub.ministeriado.domain.FuncaoAtribuida;
import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.ministeriado.domain.MinisteriadoFuncao;
import com.mathdev.ministryhub.ministeriado.domain.MinisteriadoSeraExcluido;
import com.mathdev.ministryhub.ministeriado.domain.Pessoa;
import com.mathdev.ministryhub.ministeriado.domain.TipoMinisteriado;
import com.mathdev.ministryhub.ministeriado.infra.MinisteriadoRepository;
import com.mathdev.ministryhub.ministeriado.infra.PessoaRepository;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

/** Regras do serviço com os repositórios e o verificador de escala simulados. O banco fica para os testes de API. */
@ExtendWith(MockitoExtension.class)
class MinisteriadoServiceTest {

    /** 02/03/2026 às 01:00 UTC ainda é dia 01/03 em São Paulo. */
    private static final Clock RELOGIO =
            Clock.fixed(Instant.parse("2026-03-02T01:00:00Z"), ZoneId.of("America/Sao_Paulo"));

    @Mock
    private MinisteriadoRepository repositorio;

    @Mock
    private PessoaRepository pessoas;

    @Mock
    private FuncaoRepository funcoes;

    @Mock
    private VinculoEscalaVerificador escalas;

    @Mock
    private ApplicationEventPublisher eventos;

    private MinisteriadoService servico;

    private final Funcao voz = comId(Funcao.criar("Voz", TipoFuncao.VOZ), 1L);
    private final Funcao violao = comId(Funcao.criar("Violão", TipoFuncao.INSTRUMENTO), 2L);

    @BeforeEach
    void criarServico() {
        servico = new MinisteriadoService(repositorio, pessoas, funcoes, escalas, eventos, RELOGIO);
    }

    @Test
    void cadastroComEmailNovoCriaAPessoaEUsaHojeNoFusoDeSaoPaulo() {
        when(funcoes.findAllById(List.of(1L))).thenReturn(List.of(voz));
        Pessoa gravada = comId(Pessoa.criar("Maria", "maria@exemplo.com"), 7L);
        when(pessoas.findByEmail("maria@exemplo.com")).thenReturn(Optional.empty(), Optional.of(gravada));
        when(repositorio.save(any(Ministeriado.class))).thenAnswer(chamada -> comId(chamada.getArgument(0), 10L));

        MinisteriadoDetalhe detalhe = servico.criar(dados("Maria", " MARIA@Exemplo.com ", null, servo(1L)));

        verify(pessoas).inserirSeNaoExistir("Maria", "maria@exemplo.com");
        assertThat(detalhe.ministeriado().getPessoa()).isSameAs(gravada);
        assertThat(detalhe.ministeriado().getDataEntrada()).isEqualTo(LocalDate.of(2026, 3, 1));
        assertThat(detalhe.podeExcluir()).isTrue();
    }

    @Test
    void cadastroComEmailExistenteReaproveitaAPessoaEMantemONomeSalvo() {
        when(funcoes.findAllById(List.of(1L))).thenReturn(List.of(voz));
        Pessoa existente = comId(Pessoa.criar("Maria Silva", "maria@exemplo.com"), 7L);
        when(pessoas.findByEmail("maria@exemplo.com")).thenReturn(Optional.of(existente));
        when(repositorio.save(any(Ministeriado.class))).thenAnswer(chamada -> comId(chamada.getArgument(0), 10L));

        MinisteriadoDetalhe detalhe = servico.criar(dados("Maria S.", "maria@exemplo.com", null, servo(1L)));

        assertThat(detalhe.ministeriado().getPessoa()).isSameAs(existente);
        assertThat(existente.getNome()).isEqualTo("Maria Silva");
        verify(pessoas, never()).inserirSeNaoExistir(any(), any());
    }

    @Test
    void pessoaQueJaEMinisteriadoDoMinisterioDa409() {
        when(funcoes.findAllById(List.of(1L))).thenReturn(List.of(voz));
        Pessoa existente = comId(Pessoa.criar("Maria", "maria@exemplo.com"), 7L);
        when(pessoas.findByEmail("maria@exemplo.com")).thenReturn(Optional.of(existente));
        when(repositorio.existsByPessoaId(7L)).thenReturn(true);

        assertThatThrownBy(() -> servico.criar(dados("Maria", "maria@exemplo.com", null, servo(1L))))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Esta pessoa já é ministeriado deste ministério.");
        verify(repositorio, never()).save(any());
    }

    @Test
    void funcaoQueNaoEDoMinisterioDa409ComOId() {
        when(funcoes.findAllById(List.of(1L, 99L))).thenReturn(List.of(voz));

        assertThatThrownBy(() -> servico.criar(dados("Maria", "maria@exemplo.com", null, servo(1L), servo(99L))))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Função 99 não encontrada.");
        verify(pessoas, never()).findByEmail(any());
    }

    @Test
    void edicaoDeNomeDePessoaCompartilhadaDa409ENaoMudaNada() {
        Ministeriado ministeriado = ministeriadoDe(comId(Pessoa.criar("Maria", "maria@exemplo.com"), 7L));
        when(repositorio.buscarCompleto(10L)).thenReturn(Optional.of(ministeriado));
        when(funcoes.findAllById(List.of(1L))).thenReturn(List.of(voz));
        when(pessoas.contarMinisteriados(7L)).thenReturn(2L);

        assertThatThrownBy(() -> servico.alterar(10L, dados("Maria Souza", "maria@exemplo.com", null, servo(1L))))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Os dados pessoais desta pessoa são compartilhados com outro ministério "
                        + "e não podem ser alterados aqui.");
        assertThat(ministeriado.getPessoa().getNome()).isEqualTo("Maria");
    }

    @Test
    void edicaoDePessoaCompartilhadaSemMudarNomeNemEmailPassa() {
        Ministeriado ministeriado = ministeriadoDe(comId(Pessoa.criar("Maria", "maria@exemplo.com"), 7L));
        when(repositorio.buscarCompleto(10L)).thenReturn(Optional.of(ministeriado));
        when(funcoes.findAllById(List.of(2L))).thenReturn(List.of(violao));

        servico.alterar(10L, dados("Maria", "MARIA@exemplo.com", null, servo(2L)));

        verify(pessoas, never()).contarMinisteriados(any());
        assertThat(ministeriado.getFuncoes()).extracting(MinisteriadoFuncao::getFuncao).containsExactly(violao);
    }

    @Test
    void edicaoDePessoaExclusivaTrocaNomeEEmail() {
        Ministeriado ministeriado = ministeriadoDe(comId(Pessoa.criar("Maria", "maria@exemplo.com"), 7L));
        when(repositorio.buscarCompleto(10L)).thenReturn(Optional.of(ministeriado));
        when(funcoes.findAllById(List.of(1L))).thenReturn(List.of(voz));
        when(pessoas.contarMinisteriados(7L)).thenReturn(1L);
        when(pessoas.existsByEmailAndIdNot("maria.souza@exemplo.com", 7L)).thenReturn(false);

        servico.alterar(10L, dados("Maria Souza", "Maria.Souza@exemplo.com", LocalDate.of(2025, 1, 5), servo(1L)));

        assertThat(ministeriado.getPessoa().getNome()).isEqualTo("Maria Souza");
        assertThat(ministeriado.getPessoa().getEmail()).isEqualTo("maria.souza@exemplo.com");
        assertThat(ministeriado.getDataEntrada()).isEqualTo(LocalDate.of(2025, 1, 5));
    }

    @Test
    void edicaoSemDataDeEntradaMantemAAtual() {
        Ministeriado ministeriado = ministeriadoDe(comId(Pessoa.criar("Maria", "maria@exemplo.com"), 7L));
        when(repositorio.buscarCompleto(10L)).thenReturn(Optional.of(ministeriado));
        when(funcoes.findAllById(List.of(1L))).thenReturn(List.of(voz));

        servico.alterar(10L, dados("Maria", "maria@exemplo.com", null, servo(1L)));

        assertThat(ministeriado.getDataEntrada()).isEqualTo(LocalDate.of(2026, 3, 1));
    }

    @Test
    void edicaoParaEmailDeOutraPessoaDa409() {
        Ministeriado ministeriado = ministeriadoDe(comId(Pessoa.criar("Maria", "maria@exemplo.com"), 7L));
        when(repositorio.buscarCompleto(10L)).thenReturn(Optional.of(ministeriado));
        when(funcoes.findAllById(List.of(1L))).thenReturn(List.of(voz));
        when(pessoas.contarMinisteriados(7L)).thenReturn(1L);
        when(pessoas.existsByEmailAndIdNot("joao@exemplo.com", 7L)).thenReturn(true);

        assertThatThrownBy(() -> servico.alterar(10L, dados("Maria", "joao@exemplo.com", null, servo(1L))))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Este e-mail já pertence a outra pessoa.");
        assertThat(ministeriado.getPessoa().getEmail()).isEqualTo("maria@exemplo.com");
    }

    @Test
    void exclusaoApagaAPessoaSemOutroVinculo() {
        Pessoa maria = comId(Pessoa.criar("Maria", "maria@exemplo.com"), 7L);
        Ministeriado ministeriado = ministeriadoDe(maria);
        when(repositorio.buscarCompleto(10L)).thenReturn(Optional.of(ministeriado));
        when(pessoas.contarMinisteriados(7L)).thenReturn(0L);

        servico.excluir(10L);

        verify(eventos).publishEvent(new MinisteriadoSeraExcluido(10L));
        verify(repositorio).delete(ministeriado);
        verify(pessoas).delete(maria);
    }

    @Test
    void exclusaoMantemAPessoaComOutroVinculo() {
        Pessoa maria = comId(Pessoa.criar("Maria", "maria@exemplo.com"), 7L);
        when(repositorio.buscarCompleto(10L)).thenReturn(Optional.of(ministeriadoDe(maria)));
        when(pessoas.contarMinisteriados(7L)).thenReturn(1L);

        servico.excluir(10L);

        verify(pessoas, never()).delete(any());
    }

    @Test
    void exclusaoDeMinisteriadoEmEscalaDa409() {
        when(repositorio.buscarCompleto(10L))
                .thenReturn(Optional.of(ministeriadoDe(comId(Pessoa.criar("Maria", "maria@exemplo.com"), 7L))));
        when(escalas.comEscala(anyCollection())).thenReturn(Set.of(10L));

        assertThatThrownBy(() -> servico.excluir(10L))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Ministeriado vinculado a uma escala não pode ser excluído. Inative-o.");
        verify(repositorio, never()).delete(any(Ministeriado.class));
        verify(eventos, never()).publishEvent(any(Object.class));
    }

    private Ministeriado ministeriadoDe(Pessoa pessoa) {
        Ministeriado ministeriado = Ministeriado.criar(pessoa, LocalDate.of(2026, 3, 1), null,
                List.of(new FuncaoAtribuida(voz, TipoMinisteriado.SERVO)));
        return comId(ministeriado, 10L);
    }

    private static DadosMinisteriado dados(
            String nome, String email, LocalDate dataEntrada, FuncaoSolicitada... funcoes) {
        return new DadosMinisteriado(nome, email, dataEntrada, null, List.of(funcoes));
    }

    private static FuncaoSolicitada servo(Long funcaoId) {
        return new FuncaoSolicitada(funcaoId, TipoMinisteriado.SERVO);
    }

    /** O id é gerado pelo banco; nos testes de unidade, preenchido à mão. */
    private static <T> T comId(T entidade, Long id) {
        ReflectionTestUtils.setField(entidade, "id", id);
        return entidade;
    }
}
