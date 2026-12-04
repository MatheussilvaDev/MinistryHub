package com.mathdev.ministryhub.ministerio.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.mathdev.ministryhub.shared.api.ProblemType;
import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Ministerios;

/**
 * Existência e status do ministério nas rotas por ministério (casos 6 e 7 da spec), usando a
 * entidade só de teste {@code NotaTeste} da etapa 2 ({@code /api/v1/test/notas}).
 */
@AutoConfigureMockMvc
class MinisterioNasRotasPorMinisterioTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void limparNotas() {
        jdbc.execute("truncate table nota_teste");
    }

    // 6
    @Test
    void ministerioInexistenteDevolve404() {
        MvcTestResult resultado = mvc.get().uri("/api/v1/test/notas")
                .header(TenantFilter.CABECALHO, "999999999")
                .exchange();

        assertThat(resultado).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(resultado).bodyJson().extractingPath("$.type").isEqualTo(ProblemType.NAO_ENCONTRADO.type().toString());
        assertThat(resultado).bodyJson().extractingPath("$.detail").isEqualTo("Ministério não encontrado.");
    }

    // 7
    @Test
    void ministerioInativoAindaPermiteLeitura() {
        String id = Ministerios.criar(mvc, "Ministério de Música");
        criarNota(id, "antes de inativar");
        Ministerios.inativar(mvc, id);

        assertThat(mvc.get().uri("/api/v1/test/notas").header(TenantFilter.CABECALHO, id))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$[*].texto").asArray().containsExactly("antes de inativar");
    }

    @Test
    void ministerioInativoRecusaEscritaCom409ENaoGrava() {
        String id = Ministerios.criar(mvc, "Ministério de Música");
        Ministerios.inativar(mvc, id);

        MvcTestResult resultado = mvc.post().uri("/api/v1/test/notas")
                .header(TenantFilter.CABECALHO, id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"texto": "depois de inativar"}
                        """)
                .exchange();

        assertThat(resultado).hasStatus(HttpStatus.CONFLICT);
        assertThat(resultado).bodyJson().extractingPath("$.type").isEqualTo(ProblemType.CONFLITO.type().toString());
        assertThat(resultado).bodyJson().extractingPath("$.detail").isEqualTo("Ministério inativo não aceita alterações.");
        assertThat(jdbc.queryForObject("select count(*) from nota_teste", Integer.class)).isZero();
    }

    @Test
    void ministerioReativadoVoltaAAceitarEscrita() {
        String id = Ministerios.criar(mvc, "Ministério de Música");
        Ministerios.inativar(mvc, id);
        mvc.patch().uri("/api/v1/ministerios/{id}/status", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"status": "ATIVO"}
                        """)
                .exchange();

        criarNota(id, "depois de reativar");
    }

    private void criarNota(String ministerio, String texto) {
        assertThat(mvc.post().uri("/api/v1/test/notas")
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"texto\": \"" + texto + "\"}"))
                .hasStatus(HttpStatus.CREATED);
    }
}
