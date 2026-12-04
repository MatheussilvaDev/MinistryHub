package com.mathdev.ministryhub.funcao.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Funcoes;
import com.mathdev.ministryhub.support.Ministerios;

/**
 * Caso 6 da spec, o teste de isolamento obrigatório de toda entidade por ministério:
 * o ministério B não lista, não lê, não altera, não desativa e não exclui a função do A.
 * Cada tentativa recebe 404, como se a função não existisse, e o banco confere que nada mudou.
 */
@AutoConfigureMockMvc
class FuncaoIsolamentoTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private String a;
    private String b;
    private String funcaoDoA;

    @BeforeEach
    void criarMinisteriosEFuncaoDoA() {
        a = Ministerios.criar(mvc, "Ministério A");
        b = Ministerios.criar(mvc, "Ministério B");
        funcaoDoA = Funcoes.criar(mvc, a, "Cajón", "INSTRUMENTO");
    }

    @Test
    void ministerioBNaoListaAFuncaoDoA() {
        assertThat(mvc.get().uri("/api/v1/funcoes").header(TenantFilter.CABECALHO, a))
                .bodyJson().extractingPath("$[*].nome").asArray().contains("Cajón");
        assertThat(mvc.get().uri("/api/v1/funcoes").header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$[*].nome").asArray().doesNotContain("Cajón").hasSize(6);
    }

    @Test
    void ministerioBNaoLeAFuncaoDoA() {
        assertThat(mvc.get().uri("/api/v1/funcoes/{id}", funcaoDoA).header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void ministerioBNaoAlteraAFuncaoDoA() {
        assertThat(mvc.put().uri("/api/v1/funcoes/{id}", funcaoDoA)
                .header(TenantFilter.CABECALHO, b)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nome": "Alterada pelo B", "tipo": "OUTRO"}
                        """))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(colunaDaFuncaoDoA("nome")).isEqualTo("Cajón");
    }

    @Test
    void ministerioBNaoDesativaAFuncaoDoA() {
        assertThat(mvc.patch().uri("/api/v1/funcoes/{id}/status", funcaoDoA)
                .header(TenantFilter.CABECALHO, b)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"ativa": false}
                        """))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(colunaDaFuncaoDoA("ativa")).isEqualTo("true");
    }

    @Test
    void ministerioBNaoExcluiAFuncaoDoA() {
        assertThat(mvc.delete().uri("/api/v1/funcoes/{id}", funcaoDoA).header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(colunaDaFuncaoDoA("nome")).isEqualTo("Cajón");
    }

    @Test
    void ministerioBPodeCriarFuncaoComONomeDaDoAEElaFicaNoB() {
        String funcaoDoB = Funcoes.criar(mvc, b, "Cajón", "INSTRUMENTO");

        assertThat(jdbc.queryForObject("select ministerio_id from funcao where id = ?", Long.class,
                Long.valueOf(funcaoDoB))).isEqualTo(Long.valueOf(b));
    }

    private String colunaDaFuncaoDoA(String coluna) {
        return jdbc.queryForObject("select " + coluna + "::text from funcao where id = ?", String.class,
                Long.valueOf(funcaoDoA));
    }
}
