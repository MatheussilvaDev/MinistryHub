package com.mathdev.ministryhub.repertorio.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.mathdev.ministryhub.ministeriado.infra.MinisteriadoRepository;
import com.mathdev.ministryhub.repertorio.domain.DadosMusica;
import com.mathdev.ministryhub.repertorio.domain.MomentoLiturgico;
import com.mathdev.ministryhub.repertorio.domain.Musica;
import com.mathdev.ministryhub.repertorio.domain.Tom;
import com.mathdev.ministryhub.repertorio.infra.MomentoLiturgicoRepository;
import com.mathdev.ministryhub.repertorio.infra.MusicaRepository;
import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

/** Regras do serviço com os repositórios e o verificador de uso simulados. O banco fica para os testes de API. */
@ExtendWith(MockitoExtension.class)
class MusicaServiceTest {

    @Mock
    private MusicaRepository repositorio;

    @Mock
    private MomentoLiturgicoRepository momentos;

    @Mock
    private MinisteriadoRepository ministeriados;

    @Mock
    private MusicaUsoVerificador uso;

    @InjectMocks
    private MusicaService servico;

    @Test
    void criarConfereADuplicidadeComTituloLimpoESemArtistaComoVazio() {
        when(momentos.findAllById(Set.of())).thenReturn(List.of());
        when(repositorio.existeComTituloEArtista("Ruah", "")).thenReturn(false);
        when(repositorio.save(any(Musica.class))).thenAnswer(chamada -> comId(chamada.getArgument(0), 5L));

        MusicaDetalhe detalhe = servico.criar(dados("  Ruah ", null), List.of());

        assertThat(detalhe.musica().getTitulo()).isEqualTo("Ruah");
        assertThat(detalhe.podeExcluir()).isTrue();
    }

    @Test
    void criarMusicaRepetidaDa409ENaoSalva() {
        when(momentos.findAllById(Set.of())).thenReturn(List.of());
        when(repositorio.existeComTituloEArtista("Ruah", "Amor e Adoração")).thenReturn(true);

        assertThatThrownBy(() -> servico.criar(dados("Ruah", " Amor e Adoração "), List.of()))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Esta música já está no repertório.");
        verify(repositorio, never()).save(any());
    }

    @Test
    void momentoQueNaoEDoMinisterioDa409ComOId() {
        MomentoLiturgico entrada = comId(MomentoLiturgico.criar("Entrada", 1), 1L);
        when(momentos.findAllById(Set.of(1L, 99L))).thenReturn(List.of(entrada));

        assertThatThrownBy(() -> servico.criar(dados("Ruah", null), List.of(1L, 99L, 1L)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Momento 99 não encontrado.");
        verify(repositorio, never()).save(any());
    }

    @Test
    void alterarParaMusicaRepetidaDa409ENaoMexeNaEntidade() {
        Musica musica = comId(Musica.criar(dados("Ruah", null), List.of()), 5L);
        when(repositorio.buscarComMomentos(5L)).thenReturn(Optional.of(musica));
        when(momentos.findAllById(Set.of())).thenReturn(List.of());
        when(repositorio.existeOutraComTituloEArtista("Santo", "", 5L)).thenReturn(true);

        assertThatThrownBy(() -> servico.alterar(5L, dados(" Santo ", null), List.of()))
                .isInstanceOf(RegraNegocioException.class);
        assertThat(musica.getTitulo()).isEqualTo("Ruah");
    }

    @Test
    void excluirMusicaEmEscalaDa409ENaoExclui() {
        Musica musica = comId(Musica.criar(dados("Ruah", null), List.of()), 5L);
        when(repositorio.buscarComMomentos(5L)).thenReturn(Optional.of(musica));
        when(uso.emEscala(anyCollection())).thenReturn(Set.of(5L));

        assertThatThrownBy(() -> servico.excluir(5L))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Música usada em escala não pode ser excluída. Desative-a.");
        verify(repositorio, never()).delete(any(Musica.class));
    }

    @Test
    void tomParaMinisteriadoQueNaoEDoMinisterioDa404() {
        when(repositorio.buscarComMomentos(5L))
                .thenReturn(Optional.of(comId(Musica.criar(dados("Ruah", null), List.of()), 5L)));
        when(ministeriados.buscarCompleto(10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servico.definirTom(5L, 10L, Tom.de("D")))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Ministeriado não encontrado.");
    }

    @Test
    void removerTomQueNaoExisteDa404() {
        when(repositorio.buscarComMomentos(5L))
                .thenReturn(Optional.of(comId(Musica.criar(dados("Ruah", null), List.of()), 5L)));

        assertThatThrownBy(() -> servico.removerTom(5L, 10L))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Este ministeriado não tem tom nesta música.");
    }

    private static DadosMusica dados(String titulo, String artista) {
        return new DadosMusica(titulo, artista, null, null, null, null);
    }

    /** O id é gerado pelo banco; nos testes de unidade, preenchido à mão. */
    private static <T> T comId(T entidade, Long id) {
        ReflectionTestUtils.setField(entidade, "id", id);
        return entidade;
    }
}
