package com.mathdev.ministryhub.escala.infra;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Escalas;
import com.mathdev.ministryhub.support.Ministeriados;
import com.mathdev.ministryhub.support.Ministerios;
import com.mathdev.ministryhub.support.Repertorio;

/**
 * A consulta que atravessa ministérios, chamada direto, sem ministério na requisição. Garante
 * que ela responde só "sim ou não" por pessoa: o resultado é sempre um subconjunto das pessoas
 * perguntadas, e nenhum dado do outro ministério sai dali (a assinatura não tem como devolver).
 */
@AutoConfigureMockMvc
class ConflitoHorarioEntreMinisteriosConsultaTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ConflitoHorarioEntreMinisteriosConsulta consulta;

    private Long a;
    private Long pessoa;
    private OffsetDateTime inicio;
    private OffsetDateTime fim;
    private String escalaDoB;

    @BeforeEach
    void montar() {
        String ministerioA = Ministerios.criar(mvc, "Ministério A");
        String b = Ministerios.criar(mvc, "Ministério B");
        a = Long.valueOf(ministerioA);
        String email = Ministeriados.emailUnico("maria");
        Ministeriados.criar(mvc, ministerioA, "Maria", email, Repertorio.idPorNome(mvc, ministerioA, "funcoes", "Voz"));
        String vozDoB = Repertorio.idPorNome(mvc, b, "funcoes", "Voz");
        String mariaNoB = Ministeriados.criar(mvc, b, "Maria", email, vozDoB);
        pessoa = jdbc.queryForObject("select pessoa_id from ministeriado where id = ?", Long.class, Long.valueOf(mariaNoB));
        escalaDoB = Escalas.criar(mvc, b, "Escala do B", Escalas.daquiA(10, 19), Escalas.daquiA(10, 21));
        Escalas.adicionarIntegrante(mvc, b, escalaDoB, mariaNoB, vozDoB);
        inicio = OffsetDateTime.parse(Escalas.daquiA(10, 20));
        fim = OffsetDateTime.parse(Escalas.daquiA(10, 22));
    }

    @Test
    void respondeSoComAsPessoasPerguntadasQueTemConflito() {
        Long outraPessoa = pessoa + 1_000_000;

        assertThat(consulta.pessoasComConflito(a, List.of(pessoa, outraPessoa), inicio, fim)).isEqualTo(Set.of(pessoa));
    }

    @Test
    void semSobreposicaoNaoHaConflito() {
        OffsetDateTime depois = OffsetDateTime.parse(Escalas.daquiA(10, 21));

        assertThat(consulta.pessoasComConflito(a, List.of(pessoa), depois, depois.plusHours(1))).isEmpty();
    }

    @Test
    void oProprioMinisterioFicaDeFora() {
        Long b = jdbc.queryForObject("select ministerio_id from escala where id = ?", Long.class, Long.valueOf(escalaDoB));

        assertThat(consulta.pessoasComConflito(b, List.of(pessoa), inicio, fim)).isEmpty();
    }

    @Test
    void escalaCanceladaNaoConta() {
        jdbc.update("update escala set status = 'CANCELADA' where id = ?", Long.valueOf(escalaDoB));

        assertThat(consulta.pessoasComConflito(a, List.of(pessoa), inicio, fim)).isEmpty();
    }

    @Test
    void semPessoasNaoConsulta() {
        assertThat(consulta.pessoasComConflito(a, List.of(), inicio, fim)).isEmpty();
    }
}
