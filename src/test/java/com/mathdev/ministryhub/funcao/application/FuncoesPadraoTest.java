package com.mathdev.ministryhub.funcao.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.IllegalTransactionStateException;

import com.mathdev.ministryhub.ministerio.domain.MinisterioCriado;
import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Ministerios;

/** Caso 1 da spec: as funções padrão nascem com o ministério, no ministério certo. */
@AutoConfigureMockMvc
class FuncoesPadraoTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ApplicationEventPublisher eventos;

    @Test
    void criarMinisterioCriaAsSeisFuncoesPadraoAtivasOrdenadasPorNome() {
        String ministerio = Ministerios.criar(mvc, "Ministério de Música");

        MvcTestResult resultado = mvc.get().uri("/api/v1/funcoes")
                .header(TenantFilter.CABECALHO, ministerio)
                .exchange();

        assertThat(resultado).hasStatus(HttpStatus.OK);
        assertThat(resultado).bodyJson().extractingPath("$[*].nome").asArray()
                .containsExactly("Baixo", "Bateria", "Guitarra", "Teclado", "Violão", "Voz");
        assertThat(resultado).bodyJson().extractingPath("$[*].tipo").asArray()
                .containsExactly("INSTRUMENTO", "INSTRUMENTO", "INSTRUMENTO", "INSTRUMENTO", "INSTRUMENTO", "VOZ");
        assertThat(resultado).bodyJson().extractingPath("$[*].ativa").asArray()
                .containsOnly(true);
    }

    @Test
    void cadaMinisterioNovoGanhaAsProprias6FuncoesGravadasComOIdDele() {
        long antes = totalDeFuncoesNoBanco();

        String a = Ministerios.criar(mvc, "Ministério A");
        String b = Ministerios.criar(mvc, "Ministério B");

        assertThat(totalDeFuncoes(a)).isEqualTo(6);
        assertThat(totalDeFuncoes(b)).isEqualTo(6);
        assertThat(totalDeFuncoesNoBanco()).isEqualTo(antes + 12);
    }

    @Test
    void ouvinteExigeATransacaoQueCriouOMinisterio() {
        String ministerio = Ministerios.criar(mvc, "Ministério de Música");

        assertThatThrownBy(() -> eventos.publishEvent(new MinisterioCriado(Long.valueOf(ministerio))))
                .isInstanceOf(IllegalTransactionStateException.class);
        assertThat(totalDeFuncoes(ministerio)).isEqualTo(6);
    }

    private long totalDeFuncoesNoBanco() {
        return jdbc.queryForObject("select count(*) from funcao", Long.class);
    }

    private int totalDeFuncoes(String ministerio) {
        return jdbc.queryForObject(
                "select count(*) from funcao where ministerio_id = ?", Integer.class, Long.valueOf(ministerio));
    }
}
