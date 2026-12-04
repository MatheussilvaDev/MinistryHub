package com.mathdev.ministryhub.escala.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.funcao.domain.TipoFuncao;
import com.mathdev.ministryhub.ministeriado.domain.FuncaoAtribuida;
import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.ministeriado.domain.Pessoa;
import com.mathdev.ministryhub.ministeriado.domain.TipoMinisteriado;
import com.mathdev.ministryhub.repertorio.domain.DadosMusica;
import com.mathdev.ministryhub.repertorio.domain.MomentoLiturgico;
import com.mathdev.ministryhub.repertorio.domain.Musica;
import com.mathdev.ministryhub.repertorio.domain.Tom;
import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

/** Regras do agregado {@link Escala}, sem banco. "Agora" é fixo: a escala é no dia seguinte. */
class EscalaTest {

    private static final ZoneOffset BRASILIA = ZoneOffset.ofHours(-3);
    private static final OffsetDateTime AGORA = OffsetDateTime.of(2026, 12, 6, 10, 0, 0, 0, BRASILIA);
    private static final OffsetDateTime INICIO = OffsetDateTime.of(2026, 12, 7, 19, 0, 0, 0, BRASILIA);
    private static final OffsetDateTime FIM = INICIO.plusHours(2);
    private static final OffsetDateTime DEPOIS_DO_FIM = FIM.plusMinutes(1);

    private final Funcao voz = comId(Funcao.criar("Voz", TipoFuncao.VOZ), 1L);
    private final Funcao violao = comId(Funcao.criar("Violão", TipoFuncao.INSTRUMENTO), 2L);
    private final Funcao bateria = comId(Funcao.criar("Bateria", TipoFuncao.INSTRUMENTO), 3L);

    private Ministeriado maria;
    private Ministeriado joao;
    private Escala escala;

    @BeforeEach
    void montar() {
        maria = ministeriado(10L, "Maria", voz, violao);
        joao = ministeriado(11L, "João", violao);
        escala = Escala.criar(dados("  Missa de domingo 19h ", "  "));
    }

    // Criação e dados

    @Test
    void nasceRascunhoComTextosLimposESemIntegrantes() {
        assertThat(escala.getStatus()).isEqualTo(StatusEscala.RASCUNHO);
        assertThat(escala.getTitulo()).isEqualTo("Missa de domingo 19h");
        assertThat(escala.getObservacoes()).isNull();
        assertThat(escala.getIntegrantes()).isEmpty();
        assertThat(escala.getMusicas()).isEmpty();
    }

    @Test
    void fimAntesDoInicioOuMaisDe24HorasSaoErroDeProgramacao() {
        assertThatThrownBy(() -> Escala.criar(new DadosEscala("Missa", INICIO, INICIO, null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("O fim da escala deve ser depois do início.");
        assertThatThrownBy(() -> Escala.criar(new DadosEscala("Missa", INICIO, INICIO.plusHours(25), null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A escala deve durar no máximo 24 horas.");
    }

    @Test
    void escalaRealizadaSoAceitaMudarAsObservacoes() {
        escala.alterar(dados("Missa de domingo 19h", "Chegar 18h30"), DEPOIS_DO_FIM);
        assertThat(escala.getObservacoes()).isEqualTo("Chegar 18h30");

        assertThatThrownBy(() -> escala.alterar(dados("Outro título", "Chegar 18h30"), DEPOIS_DO_FIM))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage(Escala.JA_REALIZADA);
        assertThat(escala.getTitulo()).isEqualTo("Missa de domingo 19h");
    }

    @Test
    void realizadaQuandoOFimChega() {
        assertThat(escala.realizada(FIM.minusSeconds(1))).isFalse();
        assertThat(escala.realizada(FIM)).isTrue();
    }

    // Ciclo de vida

    @Test
    void publicarSemIntegranteDa409() {
        assertThatThrownBy(() -> escala.publicar(AGORA))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage(Escala.SEM_INTEGRANTES);
        assertThat(escala.getStatus()).isEqualTo(StatusEscala.RASCUNHO);
    }

    @Test
    void publicarComIntegranteEPublicarDeNovoNaoMudaNada() {
        escala.adicionarIntegrante(maria, List.of(voz), AGORA);

        escala.publicar(AGORA);
        escala.publicar(AGORA);

        assertThat(escala.getStatus()).isEqualTo(StatusEscala.PUBLICADA);
    }

    @Test
    void soRascunhoEExcluidoESoPublicadaECancelada() {
        escala.exigirExcluivel();
        assertThatThrownBy(() -> escala.cancelar(AGORA))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage(Escala.RASCUNHO_NAO_CANCELA);

        escala.adicionarIntegrante(maria, List.of(voz), AGORA);
        escala.publicar(AGORA);
        assertThatThrownBy(escala::exigirExcluivel)
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage(Escala.SO_RASCUNHO_EXCLUI);

        escala.cancelar(AGORA);
        escala.cancelar(AGORA);
        assertThat(escala.getStatus()).isEqualTo(StatusEscala.CANCELADA);
    }

    @Test
    void escalaCanceladaNaoAceitaNenhumaAlteracao() {
        EscalaIntegrante integrante = comId(escala.adicionarIntegrante(maria, List.of(voz), AGORA), 90L);
        escala.publicar(AGORA);
        escala.cancelar(AGORA);

        assertThatThrownBy(() -> escala.adicionarIntegrante(joao, List.of(violao), AGORA))
                .hasMessage(Escala.CANCELADA);
        assertThatThrownBy(() -> escala.alterar(dados("Missa de domingo 19h", "obs"), AGORA))
                .hasMessage(Escala.CANCELADA);
        assertThatThrownBy(() -> escala.registrarConfirmacao(90L, Confirmacao.CONFIRMADO, null, Instant.now()))
                .hasMessage(Escala.CANCELADA);
        assertThatThrownBy(() -> escala.publicar(AGORA)).hasMessage(Escala.CANCELADA);
        assertThat(integrante.getConfirmacao()).isEqualTo(Confirmacao.PENDENTE);
    }

    @Test
    void escalaRealizadaNaoMudaIntegrantesNemMusicasMasAceitaConfirmacao() {
        EscalaIntegrante integrante = comId(escala.adicionarIntegrante(maria, List.of(voz), AGORA), 90L);

        assertThatThrownBy(() -> escala.adicionarIntegrante(joao, List.of(violao), DEPOIS_DO_FIM))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage(Escala.JA_REALIZADA);
        assertThatThrownBy(() -> escala.removerIntegrante(90L, DEPOIS_DO_FIM)).hasMessage(Escala.JA_REALIZADA);
        assertThatThrownBy(() -> escala.definirMusicas(List.of(), DEPOIS_DO_FIM)).hasMessage(Escala.JA_REALIZADA);
        assertThatThrownBy(() -> escala.publicar(DEPOIS_DO_FIM)).hasMessage(Escala.JA_REALIZADA);

        escala.registrarConfirmacao(90L, Confirmacao.CONFIRMADO, null, Instant.now());
        assertThat(integrante.getConfirmacao()).isEqualTo(Confirmacao.CONFIRMADO);
    }

    // Integrantes

    @Test
    void ministeriadoInativoNaoEEscalado() {
        maria.inativar();

        assertThatThrownBy(() -> escala.adicionarIntegrante(maria, List.of(voz), AGORA))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage(Escala.MINISTERIADO_INATIVO);
    }

    @Test
    void funcaoQueNaoEDoMinisteriadoDa409() {
        assertThatThrownBy(() -> escala.adicionarIntegrante(joao, List.of(violao, bateria), AGORA))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("A função Bateria não é deste ministeriado.");
        assertThat(escala.getIntegrantes()).isEmpty();
    }

    @Test
    void funcaoDesativadaNaoEntraMasAQueJaEstavaContinua() {
        EscalaIntegrante integrante = comId(escala.adicionarIntegrante(maria, List.of(violao), AGORA), 90L);
        violao.desativar();

        assertThatThrownBy(() -> escala.adicionarIntegrante(joao, List.of(violao), AGORA))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("A função Violão está desativada e não pode ser escalada.");

        escala.alterarFuncoesDoIntegrante(90L, List.of(violao, voz), AGORA);
        assertThat(integrante.getFuncoes()).containsExactlyInAnyOrder(violao, voz);
    }

    @Test
    void mesmoMinisteriadoDuasVezesDa409() {
        escala.adicionarIntegrante(maria, List.of(voz), AGORA);

        assertThatThrownBy(() -> escala.adicionarIntegrante(maria, List.of(violao), AGORA))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage(Escala.JA_NA_ESCALA);
    }

    @Test
    void integranteNovoNasceSemConfirmacaoENaoMudaADosOutros() {
        EscalaIntegrante primeiro = comId(escala.adicionarIntegrante(maria, List.of(voz), AGORA), 90L);
        escala.registrarConfirmacao(90L, Confirmacao.CONFIRMADO, null, Instant.now());

        EscalaIntegrante segundo = escala.adicionarIntegrante(joao, List.of(violao), AGORA);

        assertThat(segundo.getConfirmacao()).isEqualTo(Confirmacao.PENDENTE);
        assertThat(segundo.getConfirmacaoOrigem()).isNull();
        assertThat(primeiro.getConfirmacao()).isEqualTo(Confirmacao.CONFIRMADO);
    }

    @Test
    void integranteDeOutraEscalaNaoEEncontrado() {
        assertThatThrownBy(() -> escala.removerIntegrante(999L, AGORA))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage(Escala.INTEGRANTE_NAO_ENCONTRADO);
    }

    // Confirmação

    @Test
    void recusaGuardaOMotivoEOutraConfirmacaoApaga() {
        EscalaIntegrante integrante = comId(escala.adicionarIntegrante(maria, List.of(voz), AGORA), 90L);
        Instant quando = Instant.parse("2026-12-03T22:10:00Z");

        escala.registrarConfirmacao(90L, Confirmacao.RECUSADO, "  Viagem  ", quando);
        assertThat(integrante.getConfirmacao()).isEqualTo(Confirmacao.RECUSADO);
        assertThat(integrante.getMotivoRecusa()).isEqualTo("Viagem");
        assertThat(integrante.getConfirmacaoOrigem()).isEqualTo(ConfirmacaoOrigem.COORDENADOR);
        assertThat(integrante.getConfirmacaoEm()).isEqualTo(quando);

        escala.registrarConfirmacao(90L, Confirmacao.CONFIRMADO, "ignorado", quando);
        assertThat(integrante.getMotivoRecusa()).isNull();
    }

    // Músicas

    @Test
    void musicasSaoRenumeradasPelaPosicaoEAListaMenorRemoveAsDoFim() {
        Musica ruah = musica(5L, "Ruah", null);
        Musica santo = musica(6L, "Santo", null);
        Musica final_ = musica(7L, "Final", null);

        escala.definirMusicas(List.of(escolha(ruah), escolha(santo), escolha(final_)), AGORA);
        EscalaMusica primeiraLinha = escala.getMusicas().getFirst();
        escala.definirMusicas(List.of(escolha(final_), escolha(ruah)), AGORA);

        assertThat(escala.getMusicas()).extracting(EscalaMusica::getOrdem).containsExactly(1, 2);
        assertThat(escala.getMusicas()).extracting(EscalaMusica::getMusica).containsExactly(final_, ruah);
        assertThat(escala.getMusicas().getFirst()).as("a linha da posição 1 é reaproveitada").isSameAs(primeiraLinha);
    }

    @Test
    void tomPadraoEOInformadoSenaoODoVocalistaSenaoOOriginal() {
        comId(escala.adicionarIntegrante(maria, List.of(voz), AGORA), 90L);
        Musica comTomDaMaria = musica(5L, "Ruah", Tom.de("C"));
        comTomDaMaria.definirTom(maria, Tom.de("D"));
        Musica soComOriginal = musica(6L, "Santo", Tom.de("G"));
        Musica semTom = musica(7L, "Final", null);

        escala.definirMusicas(List.of(
                new MusicaEscolhida(comTomDaMaria, null, Tom.de("E"), 10L),
                new MusicaEscolhida(comTomDaMaria, null, null, 10L),
                new MusicaEscolhida(soComOriginal, null, null, 10L),
                new MusicaEscolhida(semTom, null, null, null)), AGORA);

        assertThat(escala.getMusicas()).extracting(EscalaMusica::getTom)
                .containsExactly(Tom.de("E"), Tom.de("D"), Tom.de("G"), null);
    }

    @Test
    void vocalistaPrecisaSerIntegranteComFuncaoDeVozNaEscala() {
        comId(escala.adicionarIntegrante(maria, List.of(violao), AGORA), 90L);
        Musica ruah = musica(5L, "Ruah", null);

        assertThatThrownBy(() -> escala.definirMusicas(List.of(new MusicaEscolhida(ruah, null, null, 10L)), AGORA))
                .as("Maria tem voz no ministério, mas nesta escala está só no violão")
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage(Escala.VOCALISTA_INVALIDO);
        assertThatThrownBy(() -> escala.definirMusicas(List.of(new MusicaEscolhida(ruah, null, null, 11L)), AGORA))
                .as("João não está na escala")
                .hasMessage(Escala.VOCALISTA_INVALIDO);
        assertThat(escala.getMusicas()).isEmpty();
    }

    @Test
    void vocalistaNaoSaiDaEscalaNemPerdeAVozEnquantoCanta() {
        comId(escala.adicionarIntegrante(maria, List.of(voz, violao), AGORA), 90L);
        escala.definirMusicas(List.of(new MusicaEscolhida(musica(5L, "Ruah", null), null, null, 10L)), AGORA);

        assertThatThrownBy(() -> escala.removerIntegrante(90L, AGORA)).hasMessage(Escala.VOCALISTA_EM_USO);
        assertThatThrownBy(() -> escala.alterarFuncoesDoIntegrante(90L, List.of(violao), AGORA))
                .hasMessage(Escala.VOCALISTA_EM_USO);
        assertThat(escala.getIntegrantes()).hasSize(1);
    }

    @Test
    void musicaEMomentoDesativadosNaoEntramMasOsQueJaEstavamContinuam() {
        Musica ruah = musica(5L, "Ruah", null);
        MomentoLiturgico entrada = comId(MomentoLiturgico.criar("Entrada", 1), 1L);
        escala.definirMusicas(List.of(new MusicaEscolhida(ruah, entrada, null, null)), AGORA);
        ruah.desativar();
        entrada.desativar();

        escala.definirMusicas(List.of(new MusicaEscolhida(ruah, entrada, null, null)), AGORA);

        Musica santo = musica(6L, "Santo", null);
        santo.desativar();
        assertThatThrownBy(() -> escala.definirMusicas(List.of(escolha(santo)), AGORA))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("A música Santo está desativada e não pode entrar na escala.");
        MomentoLiturgico comunhao = comId(MomentoLiturgico.criar("Comunhão", 9), 2L);
        comunhao.desativar();
        assertThatThrownBy(() -> escala.definirMusicas(List.of(new MusicaEscolhida(ruah, comunhao, null, null)), AGORA))
                .hasMessage("O momento Comunhão está desativado e não pode entrar na escala.");
        assertThat(escala.getMusicas()).extracting(EscalaMusica::getMusica).containsExactly(ruah);
    }

    private static DadosEscala dados(String titulo, String observacoes) {
        return new DadosEscala(titulo, INICIO, FIM, "Matriz", observacoes);
    }

    private static MusicaEscolhida escolha(Musica musica) {
        return new MusicaEscolhida(musica, null, null, null);
    }

    private static Musica musica(Long id, String titulo, Tom tomOriginal) {
        return comId(Musica.criar(new DadosMusica(titulo, null, tomOriginal, null, null, null), List.of()), id);
    }

    private static Ministeriado ministeriado(Long id, String nome, Funcao... funcoes) {
        Pessoa pessoa = comId(Pessoa.criar(nome, nome.toLowerCase() + "@exemplo.com"), id + 100);
        List<FuncaoAtribuida> atribuidas = Arrays.stream(funcoes)
                .map(funcao -> new FuncaoAtribuida(funcao, TipoMinisteriado.SERVO))
                .toList();
        return comId(Ministeriado.criar(pessoa, LocalDate.of(2026, 1, 1), null, atribuidas), id);
    }

    private static <T> T comId(T entidade, Long id) {
        ReflectionTestUtils.setField(entidade, "id", id);
        return entidade;
    }
}
