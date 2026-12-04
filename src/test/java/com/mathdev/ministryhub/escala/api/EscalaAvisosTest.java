package com.mathdev.ministryhub.escala.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Escalas;
import com.mathdev.ministryhub.support.Ministeriados;
import com.mathdev.ministryhub.support.Ministerios;
import com.mathdev.ministryhub.support.Repertorio;

/**
 * Casos 4, 5 e 6 da spec: os avisos calculados com dados reais. Maria é ministeriado do A e,
 * com o mesmo e-mail (a mesma pessoa), do B.
 */
@AutoConfigureMockMvc
class EscalaAvisosTest extends AbstractIntegrationTest {

    private static final String TITULO_DO_B = "Culto reservado do B";
    private static final String NOME_DO_B = "Ministério B Reservado";

    @Autowired
    private MockMvcTester mvc;

    private String a;
    private String b;
    private String vozDoA;
    private String mariaNoA;
    private String mariaNoB;
    private String vozDoB;
    private String escala;

    @BeforeEach
    void montar() {
        a = Ministerios.criar(mvc, "Ministério A");
        b = Ministerios.criar(mvc, NOME_DO_B);
        vozDoA = Repertorio.idPorNome(mvc, a, "funcoes", "Voz");
        vozDoB = Repertorio.idPorNome(mvc, b, "funcoes", "Voz");
        String email = Ministeriados.emailUnico("maria");
        mariaNoA = Ministeriados.criar(mvc, a, "Maria", email, vozDoA);
        mariaNoB = Ministeriados.criar(mvc, b, "Maria", email, vozDoB);
        escala = Escalas.criar(mvc, a, "Missa das 19h", Escalas.daquiA(10, 19), Escalas.daquiA(10, 21));
        Escalas.adicionarIntegrante(mvc, a, escala, mariaNoA, vozDoA);
    }

    // Caso 4

    @Test
    void conflitoNoMesmoMinisterioCitaAOutraEscala() {
        String ensaio = Escalas.criar(mvc, a, "Ensaio geral", Escalas.daquiA(10, 18), Escalas.daquiA(10, 20));
        Escalas.adicionarIntegrante(mvc, a, ensaio, mariaNoA, vozDoA);

        MvcTestResult resultado = Escalas.buscar(mvc, a, escala);

        assertThat(resultado).bodyJson().extractingPath("$.avisos[0].tipo").isEqualTo("CONFLITO_HORARIO");
        assertThat(resultado).bodyJson().extractingPath("$.avisos[0].escalaId").isEqualTo(Integer.valueOf(ensaio));
        assertThat(resultado).bodyJson().extractingPath("$.avisos[0].mensagem").asString()
                .startsWith("Maria também está na escala \"Ensaio geral\" de ")
                .endsWith(" às 18:00.");
    }

    @Test
    void escalaQueSoEncostaOuFoiCanceladaNaoConflita() {
        String antes = Escalas.criar(mvc, a, "Ensaio", Escalas.daquiA(10, 17), Escalas.daquiA(10, 19));
        Escalas.adicionarIntegrante(mvc, a, antes, mariaNoA, vozDoA);
        String cancelada = Escalas.criar(mvc, a, "Cancelada", Escalas.daquiA(10, 19), Escalas.daquiA(10, 20));
        Escalas.adicionarIntegrante(mvc, a, cancelada, mariaNoA, vozDoA);
        assertThat(Escalas.publicar(mvc, a, cancelada)).hasStatus(HttpStatus.OK);
        assertThat(mvc.post().uri("/api/v1/escalas/{id}/cancelar", cancelada).header(TenantFilter.CABECALHO, a))
                .hasStatus(HttpStatus.OK);

        assertThat(Escalas.buscar(mvc, a, escala)).bodyJson().extractingPath("$.avisos").asArray().isEmpty();
    }

    // Caso 5

    @Test
    void conflitoEmOutroMinisterioEAvisoGenericoSemNadaDoOutroMinisterio() {
        String doB = Escalas.criar(mvc, b, TITULO_DO_B, Escalas.daquiA(10, 20), Escalas.daquiA(10, 22));
        Escalas.adicionarIntegrante(mvc, b, doB, mariaNoB, vozDoB);

        MvcTestResult resultado = Escalas.buscar(mvc, a, escala);

        assertThat(resultado).bodyJson().extractingPath("$.avisos[0].tipo")
                .isEqualTo("CONFLITO_HORARIO_OUTRO_MINISTERIO");
        assertThat(resultado).bodyJson().extractingPath("$.avisos[0].mensagem")
                .isEqualTo("Esta pessoa já está escalada em outro compromisso neste horário.");
        assertThat(resultado).bodyJson().extractingPath("$.avisos[0].ministeriadoId").isEqualTo(Integer.valueOf(mariaNoA));
        assertThat(resultado).bodyJson().extractingPath("$.avisos[0].escalaId").isNull();
        String corpo = new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(corpo).doesNotContain(TITULO_DO_B, NOME_DO_B, "\"escalaId\":" + doB,
                "\"ministeriadoId\":" + mariaNoB + ",");
    }

    @Test
    void oOutroMinisterioTambemVeOAvisoGenerico() {
        String doB = Escalas.criar(mvc, b, TITULO_DO_B, Escalas.daquiA(10, 20), Escalas.daquiA(10, 22));
        Escalas.adicionarIntegrante(mvc, b, doB, mariaNoB, vozDoB);

        MvcTestResult resultado = Escalas.buscar(mvc, b, doB);

        assertThat(resultado).bodyJson().extractingPath("$.avisos[*].tipo").asArray()
                .containsExactly("CONFLITO_HORARIO_OUTRO_MINISTERIO");
        String corpo = new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(corpo).doesNotContain("Missa das 19h", "Ministério A");
    }

    // Caso 6

    @Test
    void funcaoSoComMinisteriadosEmPreparacao() {
        String bateria = Repertorio.idPorNome(mvc, a, "funcoes", "Bateria");
        String paulo = Ministeriados.campo(Ministeriados.cadastrar(mvc, a,
                Ministeriados.corpo("Paulo", Ministeriados.emailUnico("paulo"), "PREPARACAO", bateria)), "$.id");
        Escalas.adicionarIntegrante(mvc, a, escala, paulo, bateria);

        MvcTestResult resultado = Escalas.buscar(mvc, a, escala);

        assertThat(resultado).bodyJson().extractingPath("$.avisos[0].tipo").isEqualTo("FUNCAO_SO_PREPARACAO");
        assertThat(resultado).bodyJson().extractingPath("$.avisos[0].funcaoId").isEqualTo(Integer.valueOf(bateria));
        assertThat(resultado).bodyJson().extractingPath("$.avisos[0].mensagem")
                .isEqualTo("A função Bateria está só com ministeriados em preparação.");
        assertThat(resultado).bodyJson()
                .extractingPath("$.integrantes[?(@.nome == 'Paulo')].funcoes[0].tipoMinisteriado")
                .asArray().containsExactly("PREPARACAO");
    }
}
