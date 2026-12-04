package com.mathdev.ministryhub.ministeriado.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Escalas;
import com.mathdev.ministryhub.support.Funcoes;
import com.mathdev.ministryhub.support.Ministeriados;
import com.mathdev.ministryhub.support.Ministerios;

/**
 * Caso 8 da spec da etapa 5 (e 9 da etapa 7), agora com uma escala de verdade: o
 * {@code VinculoEscalaVerificador} é o real, do módulo {@code escala}.
 */
@AutoConfigureMockMvc
class MinisteriadoEmEscalaTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    private String ministerio;
    private String id;
    private String escala;

    @BeforeEach
    void criarMinisteriadoEmEscala() {
        ministerio = Ministerios.criar(mvc, "Ministério de Música");
        String cajon = Funcoes.criar(mvc, ministerio, "Cajón", "INSTRUMENTO");
        id = Ministeriados.criar(mvc, ministerio, "Rita", Ministeriados.emailUnico("rita"), cajon);
        Ministeriados.criar(mvc, ministerio, "Sem escala", Ministeriados.emailUnico("livre"), cajon);
        escala = Escalas.criar(mvc, ministerio, "Missa", 10);
        Escalas.adicionarIntegrante(mvc, ministerio, escala, id, cajon);
    }

    @Test
    void excluirMinisteriadoEmEscalaDa409EEleContinua() {
        assertThat(mvc.delete().uri("/api/v1/ministeriados/{id}", id).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail")
                .isEqualTo("Ministeriado vinculado a uma escala não pode ser excluído. Inative-o.");

        assertThat(mvc.get().uri("/api/v1/ministeriados/{id}", id).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.podeExcluir").isEqualTo(false);
    }

    @Test
    void listagemMostraQuemNaoPodeSerExcluido() {
        assertThat(mvc.get().uri("/api/v1/ministeriados").header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.conteudo[*].podeExcluir").asArray().containsExactly(false, true);
    }

    @Test
    void depoisDeExcluirORascunhoOMinisteriadoPodeSerExcluido() {
        assertThat(mvc.delete().uri("/api/v1/escalas/{id}", escala).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.delete().uri("/api/v1/ministeriados/{id}", id).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.NO_CONTENT);
    }
}
