package com.mathdev.ministryhub.shared.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;
import com.mathdev.ministryhub.shared.api.ProblemType;
import com.mathdev.ministryhub.shared.tenant.support.NotaTesteRepository;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Ministerios;

/**
 * Teste de isolamento entre ministérios (obrigatório para toda entidade por ministério),
 * feito com a entidade só de teste {@code NotaTeste} contra um PostgreSQL real.
 *
 * <p>Os ministérios A e B são criados pela API antes de cada teste: o verificador de acesso
 * recusa ministério inexistente (404), e a {@code nota_teste} tem chave estrangeira para
 * {@code ministerio}.
 */
@AutoConfigureMockMvc
class IsolamentoPorMinisterioTest extends AbstractIntegrationTest {

    private String a;
    private String b;

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private NotaTesteRepository repositorio;

    @BeforeEach
    void limparNotasECriarOsMinisterios() {
        jdbc.execute("truncate table nota_teste");
        a = Ministerios.criar(mvc, "Ministério A");
        b = Ministerios.criar(mvc, "Ministério B");
    }

    // 1
    @Test
    void ministerioBNaoListaANotaDoMinisterioA() {
        criarNota(a, "nota do A");

        assertThat(mvc.get().uri("/api/v1/test/notas").header(TenantFilter.CABECALHO, a))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$[*].texto").asArray().containsExactly("nota do A");
        assertThat(mvc.get().uri("/api/v1/test/notas").header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$").asArray().isEmpty();
    }

    // 2
    @Test
    void ministerioBBuscandoANotaDoAPorIdRecebe404() {
        long id = criarNota(a, "nota do A");

        assertThat(mvc.get().uri("/api/v1/test/notas/{id}", id).header(TenantFilter.CABECALHO, a))
                .hasStatus(HttpStatus.OK);
        assertThat(mvc.get().uri("/api/v1/test/notas/{id}", id).header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    // 3
    @Test
    void ministerioBAlterandoANotaDoARecebe404EANotaNaoMuda() {
        long id = criarNota(a, "nota do A");

        MvcTestResult resultado = mvc.put().uri("/api/v1/test/notas/{id}", id)
                .header(TenantFilter.CABECALHO, b)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"texto": "alterada pelo B"}
                        """)
                .exchange();

        assertThat(resultado).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(jdbc.queryForObject("select texto from nota_teste where id = ?", String.class, id))
                .isEqualTo("nota do A");
    }

    @Test
    void ministerioAAlteraAPropriaNota() {
        long id = criarNota(a, "nota do A");

        MvcTestResult resultado = mvc.put().uri("/api/v1/test/notas/{id}", id)
                .header(TenantFilter.CABECALHO, a)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"texto": "alterada pelo A"}
                        """)
                .exchange();

        assertThat(resultado).hasStatus(HttpStatus.OK);
        assertThat(jdbc.queryForObject("select texto from nota_teste where id = ?", String.class, id))
                .isEqualTo("alterada pelo A");
    }

    // 4
    @Test
    void requisicaoSemCabecalhoEmRotaPorMinisterioRecebe400ENaoGravaNada() {
        MvcTestResult resultado = mvc.post().uri("/api/v1/test/notas")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"texto": "sem ministério"}
                        """)
                .exchange();

        assertThat(resultado).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.type").isEqualTo(ProblemType.REQUISICAO_INVALIDA.type().toString());
        assertThat(totalDeNotasNoBanco()).isZero();
    }

    // 5
    @Test
    void cabecalhoNaoNumericoRecebe400() {
        assertThat(mvc.get().uri("/api/v1/test/notas").header(TenantFilter.CABECALHO, "abc"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.type").isEqualTo(ProblemType.REQUISICAO_INVALIDA.type().toString());
    }

    // 6
    @Test
    void rotaGlobalSemCabecalhoNaoEBloqueadaPeloFiltro() {
        assertThat(mvc.get().uri("/api/v1/ministerios/test/notas")).hasStatus(HttpStatus.OK);
        assertThat(mvc.get().uri("/actuator/health")).hasStatus(HttpStatus.OK);
    }

    @Test
    void rotaGlobalNaoEnxergaEntidadePorMinisterioMesmoComCabecalho() {
        criarNota(a, "nota do A");

        assertThat(mvc.get().uri("/api/v1/ministerios/test/notas").header(TenantFilter.CABECALHO, a))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$").asArray().isEmpty();
    }

    // 7
    @Test
    void consultaForaDeRequisicaoSemMinisterioNoContextoNaoEnxergaNada() {
        criarNota(a, "nota do A");
        criarNota(b, "nota do B");

        assertThat(totalDeNotasNoBanco()).isEqualTo(2);
        assertThat(TenantContext.atual()).isEmpty();
        assertThat(repositorio.findAll()).isEmpty();
        assertThat(repositorio.count()).isZero();
    }

    // 8
    @Test
    void contextoELimpoAoFimDaRequisicao() {
        criarNota(a, "nota do A");

        assertThat(TenantContext.atual()).isEmpty();
        assertThat(repositorio.findAll()).isEmpty();
    }

    @Test
    void ministerioIdNoCorpoEIgnoradoEOHibernateGravaOMinisterioDoCabecalho() {
        MvcTestResult resultado = mvc.post().uri("/api/v1/test/notas")
                .header(TenantFilter.CABECALHO, a)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"texto": "tentando gravar no B", "ministerioId": %s}
                        """.formatted(b))
                .exchange();

        assertThat(resultado).hasStatus(HttpStatus.CREATED);
        assertThat(jdbc.queryForObject("select ministerio_id from nota_teste", Long.class))
                .isEqualTo(Long.valueOf(a));
    }

    private long criarNota(String ministerio, String texto) {
        MvcTestResult resultado = mvc.post().uri("/api/v1/test/notas")
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"texto\": \"" + texto + "\"}")
                .exchange();

        assertThat(resultado).hasStatus(HttpStatus.CREATED);
        String corpo = new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        Number id = JsonPath.read(corpo, "$.id");
        return id.longValue();
    }

    private int totalDeNotasNoBanco() {
        return jdbc.queryForObject("select count(*) from nota_teste", Integer.class);
    }
}
