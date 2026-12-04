package com.mathdev.ministryhub.ministeriado.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Funcoes;
import com.mathdev.ministryhub.support.Ministeriados;
import com.mathdev.ministryhub.support.Ministerios;

/**
 * Caso 11 da spec, o teste de isolamento obrigatório de toda entidade por ministério: o
 * ministério B não lista, não lê, não altera, não inativa e não exclui o ministeriado do A, e
 * não consegue vincular uma função do A. Cada tentativa sobre o ministeriado recebe 404, como
 * se ele não existisse, e o banco confere que nada mudou.
 */
@AutoConfigureMockMvc
class MinisteriadoIsolamentoTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private String a;
    private String b;
    private String funcaoDoA;
    private String funcaoDoB;
    private String email;
    private String ministeriadoDoA;

    @BeforeEach
    void criarMinisteriosEMinisteriadoDoA() {
        a = Ministerios.criar(mvc, "Ministério A");
        b = Ministerios.criar(mvc, "Ministério B");
        funcaoDoA = Funcoes.criar(mvc, a, "Cajón", "INSTRUMENTO");
        funcaoDoB = Funcoes.criar(mvc, b, "Cajón", "INSTRUMENTO");
        email = Ministeriados.emailUnico("rita");
        ministeriadoDoA = Ministeriados.criar(mvc, a, "Rita", email, funcaoDoA);
    }

    @Test
    void ministerioBNaoListaOMinisteriadoDoA() {
        assertThat(mvc.get().uri("/api/v1/ministeriados").header(TenantFilter.CABECALHO, a))
                .bodyJson().extractingPath("$.totalElementos").isEqualTo(1);
        assertThat(mvc.get().uri("/api/v1/ministeriados?nome=Rita").header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.totalElementos").isEqualTo(0);
    }

    @Test
    void ministerioBNaoLeOMinisteriadoDoA() {
        assertThat(mvc.get().uri("/api/v1/ministeriados/{id}", ministeriadoDoA).header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void ministerioBNaoAlteraOMinisteriadoDoA() {
        assertThat(mvc.put().uri("/api/v1/ministeriados/{id}", ministeriadoDoA)
                .header(TenantFilter.CABECALHO, b)
                .contentType(MediaType.APPLICATION_JSON)
                .content(Ministeriados.corpo("Alterada pelo B", email, "SERVO", funcaoDoB)))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(jdbc.queryForObject("select nome from pessoa where email = ?", String.class, email))
                .isEqualTo("Rita");
    }

    @Test
    void ministerioBNaoInativaOMinisteriadoDoA() {
        assertThat(mvc.patch().uri("/api/v1/ministeriados/{id}/status", ministeriadoDoA)
                .header(TenantFilter.CABECALHO, b)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"INATIVO\"}"))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(colunaDoMinisteriadoDoA("status")).isEqualTo("ATIVO");
    }

    @Test
    void ministerioBNaoExcluiOMinisteriadoDoA() {
        assertThat(mvc.delete().uri("/api/v1/ministeriados/{id}", ministeriadoDoA).header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(colunaDoMinisteriadoDoA("status")).isEqualTo("ATIVO");
    }

    @Test
    void ministerioBNaoVinculaFuncaoDoA() {
        assertThat(Ministeriados.cadastrar(mvc, b,
                        Ministeriados.corpo("Paulo", Ministeriados.emailUnico("paulo"), "SERVO", funcaoDoA)))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail").isEqualTo("Função " + funcaoDoA + " não encontrada.");
    }

    @Test
    void mesmaPessoaNoBFicaNoBSemMexerNoA() {
        String noB = Ministeriados.criar(mvc, b, "Rita", email, funcaoDoB);

        assertThat(jdbc.queryForObject("select ministerio_id from ministeriado where id = ?", Long.class,
                Long.valueOf(noB))).isEqualTo(Long.valueOf(b));
        assertThat(jdbc.queryForObject("select ministerio_id from ministeriado_funcao where ministeriado_id = ?",
                Long.class, Long.valueOf(noB))).isEqualTo(Long.valueOf(b));
        assertThat(colunaDoMinisteriadoDoA("ministerio_id")).isEqualTo(a);
    }

    @Test
    void bancoRecusaVinculoComFuncaoDeOutroMinisterio() {
        // A aplicação já impede (teste acima); aqui a FK composta barra até um insert direto.
        assertThatThrownBy(() -> jdbc.update("""
                insert into ministeriado_funcao
                    (ministerio_id, ministeriado_id, funcao_id, tipo_ministeriado, criado_em, atualizado_em)
                values (?, ?, ?, 'SERVO', now(), now())
                """, Long.valueOf(a), Long.valueOf(ministeriadoDoA), Long.valueOf(funcaoDoB)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private String colunaDoMinisteriadoDoA(String coluna) {
        return jdbc.queryForObject("select " + coluna + "::text from ministeriado where id = ?", String.class,
                Long.valueOf(ministeriadoDoA));
    }
}
