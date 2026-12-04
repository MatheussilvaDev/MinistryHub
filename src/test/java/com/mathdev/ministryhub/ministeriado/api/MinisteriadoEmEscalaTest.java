package com.mathdev.ministryhub.ministeriado.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

import java.util.Collection;
import java.util.HashSet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.mathdev.ministryhub.ministeriado.application.VinculoEscalaVerificador;
import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Funcoes;
import com.mathdev.ministryhub.support.Ministeriados;
import com.mathdev.ministryhub.support.Ministerios;

/**
 * Caso 8 da spec. Até a etapa 7 não há escalas, então o verificador é simulado: aqui, todo
 * ministeriado consultado está em alguma escala.
 */
@AutoConfigureMockMvc
class MinisteriadoEmEscalaTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private VinculoEscalaVerificador escalas;

    private String ministerio;
    private String id;

    @BeforeEach
    void criarMinisteriadoEmEscala() {
        when(escalas.comEscala(anyCollection()))
                .thenAnswer(chamada -> new HashSet<>(chamada.<Collection<Long>>getArgument(0)));
        ministerio = Ministerios.criar(mvc, "Ministério de Música");
        String cajon = Funcoes.criar(mvc, ministerio, "Cajón", "INSTRUMENTO");
        id = Ministeriados.criar(mvc, ministerio, "Rita", Ministeriados.emailUnico("rita"), cajon);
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
    void listagemMostraQueNaoPodeExcluir() {
        assertThat(mvc.get().uri("/api/v1/ministeriados").header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.conteudo[0].podeExcluir").isEqualTo(false);
    }
}
