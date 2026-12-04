package com.mathdev.ministryhub.repertorio.api;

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
import com.mathdev.ministryhub.support.Ministerios;
import com.mathdev.ministryhub.support.Repertorio;

/**
 * Caso 7 da spec da etapa 6 (e 9 da etapa 7), agora com uma escala de verdade: música e
 * momento usados em escala não são excluídos, só desativados.
 */
@AutoConfigureMockMvc
class MusicaEmEscalaTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    private String ministerio;
    private String id;
    private String momento;

    @BeforeEach
    void criarMusicaEmEscala() {
        ministerio = Ministerios.criar(mvc, "Ministério de Música");
        id = Repertorio.criarMusica(mvc, ministerio, "Ruah", "Amor e Adoração");
        Repertorio.criarMusica(mvc, ministerio, "Santo", "Shalom");
        momento = Repertorio.idPorNome(mvc, ministerio, "momentos", "Entrada");
        String escala = Escalas.criar(mvc, ministerio, "Missa", 10);
        assertThat(Escalas.definirMusicas(mvc, ministerio, escala, """
                [{"musicaId": %s, "momentoId": %s}]
                """.formatted(id, momento))).hasStatus(HttpStatus.OK);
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
    void listagemMostraQualNaoPodeSerExcluida() {
        assertThat(mvc.get().uri("/api/v1/musicas").header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.conteudo[*].podeExcluir").asArray().containsExactly(false, true);
    }

    @Test
    void excluirMomentoUsadoSoNaEscalaDa409() {
        assertThat(mvc.delete().uri("/api/v1/momentos/{id}", momento).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail").isEqualTo("Momento em uso. Desative-o em vez de excluir.");
    }
}
