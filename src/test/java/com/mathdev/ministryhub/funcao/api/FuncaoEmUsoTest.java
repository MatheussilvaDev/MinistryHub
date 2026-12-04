package com.mathdev.ministryhub.funcao.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.mathdev.ministryhub.funcao.application.FuncaoUsoVerificador;
import com.mathdev.ministryhub.shared.api.ProblemType;
import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Funcoes;
import com.mathdev.ministryhub.support.Ministerios;

/**
 * Caso 5 da spec com a função em uso, com o verificador simulado ({@code @MockitoBean}; sem
 * stub, responde {@code false}). O uso real, por um ministeriado, é coberto no
 * {@code MinisteriadoApiTest} (etapa 5).
 *
 * <p>A rede de segurança usa a tabela só de teste {@code uso_funcao_teste}, que aponta para
 * {@code funcao} com {@code ON DELETE RESTRICT}, como {@code ministeriado_funcao} faz.
 */
@AutoConfigureMockMvc
class FuncaoEmUsoTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private FuncaoUsoVerificador usoVerificador;

    private String ministerio;
    private String funcao;

    @BeforeEach
    void criarFuncao() {
        ministerio = Ministerios.criar(mvc, "Ministério de Música");
        funcao = Funcoes.criar(mvc, ministerio, "Cajón", "INSTRUMENTO");
    }

    @Test
    void excluirFuncaoEmUsoDevolve409EElaContinua() {
        when(usoVerificador.emUso(Long.valueOf(funcao))).thenReturn(true);

        assertConflito(excluir(), "Função em uso. Desative-a em vez de excluir.");
        assertThat(buscar()).hasStatus(HttpStatus.OK);
    }

    @Test
    void funcaoEmUsoPodeSerDesativada() {
        when(usoVerificador.emUso(Long.valueOf(funcao))).thenReturn(true);

        assertThat(mvc.patch().uri("/api/v1/funcoes/{id}/status", funcao)
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType("application/json")
                .content("""
                        {"ativa": false}
                        """))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.ativa").isEqualTo(false);
    }

    @Test
    void chaveEstrangeiraBarraAExclusaoMesmoSeOVerificadorFalhar() {
        jdbc.update("insert into uso_funcao_teste (funcao_id, criado_em, atualizado_em) values (?, now(), now())",
                Long.valueOf(funcao));

        assertConflito(excluir(), "O registro está vinculado a outros dados.");
        assertThat(buscar()).hasStatus(HttpStatus.OK);
    }

    private MvcTestResult excluir() {
        return mvc.delete().uri("/api/v1/funcoes/{id}", funcao).header(TenantFilter.CABECALHO, ministerio).exchange();
    }

    private MvcTestResult buscar() {
        return mvc.get().uri("/api/v1/funcoes/{id}", funcao).header(TenantFilter.CABECALHO, ministerio).exchange();
    }

    private static void assertConflito(MvcTestResult resultado, String detail) {
        assertThat(resultado).hasStatus(HttpStatus.CONFLICT);
        assertThat(resultado).bodyJson().extractingPath("$.type").isEqualTo(ProblemType.CONFLITO.type().toString());
        assertThat(resultado).bodyJson().extractingPath("$.detail").isEqualTo(detail);
    }
}
