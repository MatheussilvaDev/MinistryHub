package com.mathdev.ministryhub.escala.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.funcao.domain.TipoFuncao;
import com.mathdev.ministryhub.ministeriado.domain.FuncaoAtribuida;
import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.ministeriado.domain.Pessoa;
import com.mathdev.ministryhub.ministeriado.domain.TipoMinisteriado;

/** Cálculo dos avisos, sem banco: os conflitos de horário chegam prontos, como o serviço os passa. */
class AvisosDaEscalaTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final OffsetDateTime AGORA = OffsetDateTime.of(2026, 12, 6, 10, 0, 0, 0, ZoneOffset.ofHours(-3));
    private static final OffsetDateTime INICIO = AGORA.plusDays(1);

    private final Funcao voz = comId(Funcao.criar("Voz", TipoFuncao.VOZ), 1L);
    private final Funcao bateria = comId(Funcao.criar("Bateria", TipoFuncao.INSTRUMENTO), 2L);

    private Ministeriado maria;
    private Ministeriado paulo;
    private Escala escala;

    @BeforeEach
    void montar() {
        maria = ministeriado(10L, "Maria", Map.of(voz, TipoMinisteriado.SERVO, bateria, TipoMinisteriado.PREPARACAO));
        paulo = ministeriado(11L, "Paulo", Map.of(bateria, TipoMinisteriado.PREPARACAO));
        escala = Escala.criar(new DadosEscala("Missa", INICIO, INICIO.plusHours(2), null, null));
    }

    @Test
    void escalaSemProblemasNaoTemAvisos() {
        escala.adicionarIntegrante(maria, List.of(voz), AGORA);

        assertThat(calcular(List.of(), Set.of())).isEmpty();
    }

    @Test
    void funcaoSoComMinisteriadosEmPreparacao() {
        escala.adicionarIntegrante(maria, List.of(voz, bateria), AGORA);
        escala.adicionarIntegrante(paulo, List.of(bateria), AGORA);

        assertThat(calcular(List.of(), Set.of()))
                .containsExactly(new Aviso(TipoAviso.FUNCAO_SO_PREPARACAO,
                        "A função Bateria está só com ministeriados em preparação.", null, 2L, null));
    }

    @Test
    void umServoNaFuncaoTiraOAviso() {
        Ministeriado ana = ministeriado(12L, "Ana", Map.of(bateria, TipoMinisteriado.SERVO));
        escala.adicionarIntegrante(paulo, List.of(bateria), AGORA);
        escala.adicionarIntegrante(ana, List.of(bateria), AGORA);

        assertThat(calcular(List.of(), Set.of())).isEmpty();
    }

    @Test
    void conflitoNoMesmoMinisterioCitaAOutraEscala() {
        escala.adicionarIntegrante(maria, List.of(voz), AGORA);
        ConflitoHorario conflito = new ConflitoHorario(10L, 77L, "Ensaio geral", INICIO.minusMinutes(30));

        assertThat(calcular(List.of(conflito), Set.of()))
                .containsExactly(new Aviso(TipoAviso.CONFLITO_HORARIO,
                        "Maria também está na escala \"Ensaio geral\" de 07/12/2026 às 09:30.", 10L, null, 77L));
    }

    @Test
    void conflitoEmOutroMinisterioNaoTemDetalhes() {
        escala.adicionarIntegrante(maria, List.of(voz), AGORA);

        assertThat(calcular(List.of(), Set.of(maria.getPessoa().getId())))
                .containsExactly(new Aviso(TipoAviso.CONFLITO_HORARIO_OUTRO_MINISTERIO,
                        "Esta pessoa já está escalada em outro compromisso neste horário.", 10L, null, null));
    }

    @Test
    void recusaEMinisteriadoInativo() {
        comId(escala.adicionarIntegrante(maria, List.of(voz), AGORA), 90L);
        escala.registrarConfirmacao(90L, Confirmacao.RECUSADO, "Viagem", Instant.now());
        maria.inativar();

        assertThat(calcular(List.of(), Set.of())).containsExactly(
                new Aviso(TipoAviso.MINISTERIADO_INATIVO, "Maria está inativo no ministério.", 10L, null, null),
                new Aviso(TipoAviso.INTEGRANTE_RECUSOU, "Maria recusou a escala: Viagem.", 10L, null, null));
    }

    @Test
    void escalaCanceladaNaoTemAvisos() {
        escala.adicionarIntegrante(paulo, List.of(bateria), AGORA);
        escala.publicar(AGORA);
        escala.cancelar(AGORA);

        assertThat(calcular(List.of(new ConflitoHorario(11L, 77L, "Outra", INICIO)), Set.of(111L))).isEmpty();
    }

    private List<Aviso> calcular(List<ConflitoHorario> conflitos, Set<Long> outroMinisterio) {
        return AvisosDaEscala.calcular(escala, conflitos, outroMinisterio, FUSO);
    }

    private static Ministeriado ministeriado(Long id, String nome, Map<Funcao, TipoMinisteriado> funcoes) {
        Pessoa pessoa = comId(Pessoa.criar(nome, nome.toLowerCase() + "@exemplo.com"), id + 100);
        List<FuncaoAtribuida> atribuidas = funcoes.entrySet().stream()
                .map(funcao -> new FuncaoAtribuida(funcao.getKey(), funcao.getValue()))
                .toList();
        return comId(Ministeriado.criar(pessoa, LocalDate.of(2026, 1, 1), null, atribuidas), id);
    }

    private static <T> T comId(T entidade, Long id) {
        ReflectionTestUtils.setField(entidade, "id", id);
        return entidade;
    }
}
