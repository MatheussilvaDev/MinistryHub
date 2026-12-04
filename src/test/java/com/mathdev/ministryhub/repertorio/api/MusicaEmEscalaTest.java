package com.mathdev.ministryhub.repertorio.api;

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

import com.mathdev.ministryhub.repertorio.application.MusicaUsoVerificador;
import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Ministerios;
import com.mathdev.ministryhub.support.Repertorio;

/**
 * Caso 7 da spec. Até a etapa 7 não há escalas, então o verificador é simulado: aqui, toda
 * música consultada está em alguma escala.
 */
@AutoConfigureMockMvc
class MusicaEmEscalaTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private MusicaUsoVerificador uso;

    private String ministerio;
    private String id;

    @BeforeEach
    void criarMusicaEmEscala() {
        when(uso.emEscala(anyCollection()))
                .thenAnswer(chamada -> new HashSet<>(chamada.<Collection<Long>>getArgument(0)));
        ministerio = Ministerios.criar(mvc, "Ministério de Música");
        id = Repertorio.criarMusica(mvc, ministerio, "Ruah", "Amor e Adoração");
    }

    @Test
    void excluirMusicaEmEscalaDa409EElaContinua() {
        assertThat(mvc.delete().uri("/api/v1/musicas/{id}", id).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail")
                .isEqualTo("Música usada em escala não pode ser excluída. Desative-a.");

        assertThat(mvc.get().uri("/api/v1/musicas/{id}", id).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.podeExcluir").isEqualTo(false);
    }

    @Test
    void listagemMostraQueNaoPodeExcluir() {
        assertThat(mvc.get().uri("/api/v1/musicas").header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.conteudo[0].podeExcluir").isEqualTo(false);
    }
}
