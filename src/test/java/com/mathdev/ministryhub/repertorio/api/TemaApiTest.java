package com.mathdev.ministryhub.repertorio.api;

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

import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Ministerios;
import com.mathdev.ministryhub.support.Ministeriados;
import com.mathdev.ministryhub.support.Repertorio;

/**
 * Rotas de {@code /api/v1/temas} contra o PostgreSQL real, incluindo o caso 1 da spec
 * (temas padrão) e a regra 8 (tema em uso não é excluído).
 */
@AutoConfigureMockMvc
class TemaApiTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private String ministerio;

    @BeforeEach
    void criarMinisterio() {
        ministerio = Ministerios.criar(mvc, "Ministério de Música");
    }

    // Caso 1
    @Test
    void ministerioNovoGanhaOsOitoTemasPadraoNaOrdem() {
        MvcTestResult resultado = mvc.get().uri("/api/v1/temas").header(TenantFilter.CABECALHO, ministerio).exchange();

        assertThat(resultado).hasStatus(HttpStatus.OK);
        assertThat(resultado).bodyJson().extractingPath("$[*].nome").asArray().containsExactly(
                "Adoração", "Cura e Libertação", "Avivamento", "Espírito Santo", "Conversão",
                "Missão/Envio", "Perdão/Misericórdia", "Marianas");
        assertThat(resultado).bodyJson().extractingPath("$[*].ordem").asArray()
                .containsExactly(1, 2, 3, 4, 5, 6, 7, 8);
        assertThat(resultado).bodyJson().extractingPath("$[*].ativo").asArray().containsOnly(true);
        assertThat(jdbc.queryForObject("select count(*) from tema where ministerio_id = ?",
                Integer.class, Long.valueOf(ministerio))).isEqualTo(8);
    }

    @Test
    void criarAlterarEListarPelaOrdem() {
        MvcTestResult criado = enviar(mvc.post().uri("/api/v1/temas"), """
                {"nome": "  Abertura  ", "ordem": 0}
                """);
        assertThat(criado).hasStatus(HttpStatus.CREATED);
        assertThat(criado).bodyJson().extractingPath("$.nome").isEqualTo("Abertura");
        String id = Ministeriados.campo(criado, "$.id");

        assertThat(enviar(mvc.put().uri("/api/v1/temas/{id}", id), """
                {"nome": "Acolhida", "ordem": 0}
                """)).hasStatus(HttpStatus.OK).bodyJson().extractingPath("$.nome").isEqualTo("Acolhida");

        assertThat(mvc.get().uri("/api/v1/temas").header(TenantFilter.CABECALHO, ministerio))
                .bodyJson().extractingPath("$[0].nome").isEqualTo("Acolhida");
    }

    @Test
    void nomeRepetidoSemDiferenciarMaiusculasDa409() {
        assertThat(enviar(mvc.post().uri("/api/v1/temas"), """
                {"nome": "CONVERSÃO", "ordem": 20}
                """))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail").isEqualTo("Já existe um tema com este nome.");
    }

    @Test
    void ordemNegativaOuAusenteDa400() {
        assertThat(enviar(mvc.post().uri("/api/v1/temas"), """
                {"nome": "Abertura", "ordem": -1}
                """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.errors.ordem").isEqualTo("Ordem não pode ser negativa.");
        assertThat(enviar(mvc.post().uri("/api/v1/temas"), """
                {"nome": "Abertura"}
                """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.errors.ordem").isEqualTo("Ordem é obrigatória.");
    }

    @Test
    void desativadoSaiDaListaDeAtivos() {
        String avivamento = Repertorio.idPorNome(mvc, ministerio, "temas", "Avivamento");

        assertThat(enviar(mvc.patch().uri("/api/v1/temas/{id}/status", avivamento), """
                {"ativo": false}
                """)).hasStatus(HttpStatus.OK).bodyJson().extractingPath("$.ativo").isEqualTo(false);

        assertThat(mvc.get().uri("/api/v1/temas?ativo=true").header(TenantFilter.CABECALHO, ministerio))
                .bodyJson().extractingPath("$[*].nome").asArray().hasSize(7).doesNotContain("Avivamento");
        assertThat(mvc.get().uri("/api/v1/temas?ativo=false").header(TenantFilter.CABECALHO, ministerio))
                .bodyJson().extractingPath("$[*].nome").asArray().containsExactly("Avivamento");
    }

    // Regra 8
    @Test
    void temaUsadoPorMusicaNaoEExcluidoESemUsoE() {
        String conversao = Repertorio.idPorNome(mvc, ministerio, "temas", "Conversão");
        String louvor = Repertorio.idPorNome(mvc, ministerio, "temas", "Marianas");
        assertThat(Repertorio.cadastrarMusica(mvc, ministerio, """
                {"titulo": "Ruah", "temaIds": [%s]}
                """.formatted(conversao))).hasStatus(HttpStatus.CREATED);

        assertThat(mvc.delete().uri("/api/v1/temas/{id}", conversao).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail").isEqualTo("Tema em uso. Desative-o em vez de excluir.");
        assertThat(mvc.delete().uri("/api/v1/temas/{id}", louvor).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/v1/temas/{id}", louvor).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    private MvcTestResult enviar(MockMvcTester.MockMvcRequestBuilder requisicao, String corpo) {
        return requisicao.header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo)
                .exchange();
    }
}
