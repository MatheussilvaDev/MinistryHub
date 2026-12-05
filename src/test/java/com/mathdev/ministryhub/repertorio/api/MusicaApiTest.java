package com.mathdev.ministryhub.repertorio.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.mathdev.ministryhub.shared.api.ProblemType;
import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Ministeriados;
import com.mathdev.ministryhub.support.Ministerios;
import com.mathdev.ministryhub.support.Repertorio;

/**
 * Rotas de {@code /api/v1/musicas} contra o PostgreSQL real: casos 2 a 4 e 6 da spec. Os tons
 * por vocalista (caso 5) estão em {@code TomVocalistaApiTest}, a música em escala (caso 7) em
 * {@code MusicaEmEscalaTest} e o isolamento (caso 8) em {@code RepertorioIsolamentoTest}.
 */
@AutoConfigureMockMvc
class MusicaApiTest extends AbstractIntegrationTest {

    private static final String INEXISTENTE = "999999999";

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private String ministerio;
    private String adoracao;
    private String conversao;

    @BeforeEach
    void criarMinisterio() {
        ministerio = Ministerios.criar(mvc, "Ministério de Música");
        adoracao = Repertorio.idPorNome(mvc, ministerio, "temas", "Adoração");
        conversao = Repertorio.idPorNome(mvc, ministerio, "temas", "Conversão");
    }

    // Caso 2
    @Test
    void criarDevolve201ComLocationETodosOsCampos() {
        MvcTestResult criada = Repertorio.cadastrarMusica(mvc, ministerio, """
                {
                  "titulo": "  Ruah ",
                  "artista": "Ministério Amor e Adoração",
                  "tomOriginal": " d ",
                  "linkCifra": "https://www.cifraclub.com.br/ministerio-amor-e-adoracao/ruah/",
                  "linkReferencia": "https://www.youtube.com/watch?v=abc123",
                  "observacoes": "Introdução só no teclado",
                  "temaIds": [%s, %s, %s]
                }
                """.formatted(conversao, adoracao, conversao));

        assertThat(criada).hasStatus(HttpStatus.CREATED);
        assertThat(criada).bodyJson().extractingPath("$.titulo").isEqualTo("Ruah");
        assertThat(criada).bodyJson().extractingPath("$.tomOriginal").isEqualTo("D");
        assertThat(criada).bodyJson().extractingPath("$.ativa").isEqualTo(true);
        assertThat(criada).bodyJson().extractingPath("$.temas[*].nome").asArray()
                .containsExactly("Adoração", "Conversão");
        assertThat(criada).bodyJson().extractingPath("$.tonsVocalistas").asArray().isEmpty();
        assertThat(criada).bodyJson().extractingPath("$.podeExcluir").isEqualTo(true);
        assertThat(criada).bodyJson().doesNotHavePath("$.ministerioId");
        assertThat(criada).bodyJson().doesNotHavePath("$.letra");

        String location = criada.getResponse().getHeader(HttpHeaders.LOCATION);
        assertThat(mvc.get().uri(location).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.linkCifra")
                .isEqualTo("https://www.cifraclub.com.br/ministerio-amor-e-adoracao/ruah/");
    }

    @Test
    void alterarSubstituiOsTemasEApagaOsOpcionaisAusentes() {
        String id = Ministeriados.campo(Repertorio.cadastrarMusica(mvc, ministerio, """
                {"titulo": "Ruah", "artista": "Amor e Adoração", "tomOriginal": "D", "temaIds": [%s]}
                """.formatted(adoracao)), "$.id");

        MvcTestResult alterada = enviar(mvc.put().uri("/api/v1/musicas/{id}", id), """
                {"titulo": "Ruah", "artista": "Amor e Adoração", "temaIds": [%s]}
                """.formatted(conversao));

        assertThat(alterada).hasStatus(HttpStatus.OK);
        assertThat(alterada).bodyJson().extractingPath("$.temas[*].nome").asArray().containsExactly("Conversão");
        assertThat(alterada).bodyJson().extractingPath("$.tomOriginal").isNull();
        assertThat(jdbc.queryForObject("select count(*) from musica_tema where musica_id = ?", Integer.class,
                Long.valueOf(id))).isEqualTo(1);
    }

    @Test
    void mesmaMusicaComCaixaEAcentosDiferentesDa409() {
        Repertorio.criarMusica(mvc, ministerio, "Glória a Deus", "Padre Zezinho");

        assertThat(Repertorio.cadastrarMusica(mvc, ministerio, """
                {"titulo": "GLORIA A DEUS", "artista": "padre zézinho"}
                """))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail").isEqualTo("Esta música já está no repertório.");
    }

    @Test
    void mesmoTituloDeOutroArtistaEPermitidoESemArtistaColideComSemArtista() {
        Repertorio.criarMusica(mvc, ministerio, "Santo", "Comunidade Shalom");
        assertThat(Repertorio.cadastrarMusica(mvc, ministerio, """
                {"titulo": "Santo", "artista": "Canção Nova"}
                """)).hasStatus(HttpStatus.CREATED);
        assertThat(Repertorio.cadastrarMusica(mvc, ministerio, """
                {"titulo": "Santo"}
                """)).hasStatus(HttpStatus.CREATED);

        assertThat(Repertorio.cadastrarMusica(mvc, ministerio, """
                {"titulo": "santo", "artista": "  "}
                """)).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void mesmaMusicaEmOutroMinisterioEPermitida() {
        Repertorio.criarMusica(mvc, ministerio, "Ruah", "Amor e Adoração");
        String outro = Ministerios.criar(mvc, "Outro Ministério");

        assertThat(Repertorio.cadastrarMusica(mvc, outro, """
                {"titulo": "Ruah", "artista": "Amor e Adoração"}
                """)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void alterarMantendoOProprioTituloComOutraCaixaNaoEDuplicidade() {
        String id = Repertorio.criarMusica(mvc, ministerio, "Ruah", "Amor e Adoração");

        assertThat(enviar(mvc.put().uri("/api/v1/musicas/{id}", id), """
                {"titulo": "RUAH", "artista": "Amor e Adoracao"}
                """)).hasStatus(HttpStatus.OK).bodyJson().extractingPath("$.titulo").isEqualTo("RUAH");
    }

    @Test
    void alterarParaOutraMusicaJaCadastradaDa409() {
        Repertorio.criarMusica(mvc, ministerio, "Ruah", "Amor e Adoração");
        String id = Repertorio.criarMusica(mvc, ministerio, "Santo", "Shalom");

        assertThat(enviar(mvc.put().uri("/api/v1/musicas/{id}", id), """
                {"titulo": "Ruah", "artista": "Amor e Adoração"}
                """)).hasStatus(HttpStatus.CONFLICT);
    }

    // Caso 3
    @ParameterizedTest
    @ValueSource(strings = {"www.cifraclub.com.br/ruah", "ftp://exemplo.com/ruah", "javascript:alert(1)"})
    void linkQueNaoEHttpDa400(String link) {
        assertThat(Repertorio.cadastrarMusica(mvc, ministerio, """
                {"titulo": "Ruah", "linkCifra": "%s", "linkReferencia": "%s"}
                """.formatted(link, link)))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.type", tipo -> assertThat(tipo).isEqualTo(ProblemType.VALIDACAO.type().toString()))
                .hasPathSatisfying("$.errors.linkCifra", erro -> assertThat(erro).isEqualTo("Deve ser uma URL http ou https."))
                .hasPathSatisfying("$.errors.linkReferencia", erro -> assertThat(erro).isNotNull());
    }

    @ParameterizedTest
    @ValueSource(strings = {"H", "C##", "Do", "C7"})
    void tomInvalidoDa400(String tom) {
        assertThat(Repertorio.cadastrarMusica(mvc, ministerio, """
                {"titulo": "Ruah", "tomOriginal": "%s"}
                """.formatted(tom)))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.errors.tomOriginal")
                .isEqualTo("Tom inválido. Use a nota de A a G, com # ou b e m para menor (ex.: C#m).");
    }

    @Test
    void semTituloDa400() {
        assertThat(Repertorio.cadastrarMusica(mvc, ministerio, """
                {"titulo": "   ", "artista": "Shalom"}
                """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.errors.titulo").isEqualTo("Título é obrigatório.");
    }

    // Caso 4
    @Test
    void temaDeOutroMinisterioETratadoComoInexistente() {
        String outro = Ministerios.criar(mvc, "Outro Ministério");
        String adoracaoDoOutro = Repertorio.idPorNome(mvc, outro, "temas", "Adoração");

        assertThat(Repertorio.cadastrarMusica(mvc, ministerio, """
                {"titulo": "Ruah", "temaIds": [%s]}
                """.formatted(adoracaoDoOutro)))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail").isEqualTo("Tema " + adoracaoDoOutro + " não encontrado.");
    }

    @Test
    void temaDesativadoDa409() {
        assertThat(enviar(mvc.patch().uri("/api/v1/temas/{id}/status", conversao), """
                {"ativo": false}
                """)).hasStatus(HttpStatus.OK);

        assertThat(Repertorio.cadastrarMusica(mvc, ministerio, """
                {"titulo": "Ruah", "temaIds": [%s]}
                """.formatted(conversao)))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail")
                .isEqualTo("O tema Conversão está desativado e não pode ser vinculado.");
    }

    // Caso 6
    @Test
    void buscaSemAcentoEncontraTituloEArtistaComAcento() {
        Repertorio.criarMusica(mvc, ministerio, "Glória", "Comunidade Católica Shalom");
        Repertorio.criarMusica(mvc, ministerio, "Santo", "José Acácio");
        Repertorio.criarMusica(mvc, ministerio, "Cordeiro de Deus", "Shalom");

        assertThat(listar("busca=gloria")).bodyJson().extractingPath("$.conteudo[*].titulo").asArray()
                .containsExactly("Glória");
        assertThat(listar("busca=ACACIO")).bodyJson().extractingPath("$.conteudo[*].titulo").asArray()
                .containsExactly("Santo");
        assertThat(listar("busca=shalom")).bodyJson().extractingPath("$.conteudo[*].titulo").asArray()
                .containsExactly("Cordeiro de Deus", "Glória");
        assertThat(listar("busca=%25")).bodyJson().extractingPath("$.totalElementos").isEqualTo(0);
    }

    @Test
    void filtroPorTemaEPaginacao() {
        Repertorio.cadastrarMusica(mvc, ministerio, """
                {"titulo": "Ruah", "temaIds": [%s, %s]}
                """.formatted(adoracao, conversao));
        Repertorio.cadastrarMusica(mvc, ministerio, """
                {"titulo": "Alma Missionária", "temaIds": [%s]}
                """.formatted(adoracao));
        Repertorio.criarMusica(mvc, ministerio, "Santo", "Shalom");

        MvcTestResult comEntrada = listar("temaId=" + adoracao);
        assertThat(comEntrada).bodyJson().extractingPath("$.conteudo[*].titulo").asArray()
                .containsExactly("Alma Missionária", "Ruah");
        assertThat(comEntrada).bodyJson().extractingPath("$.conteudo[1].temas[*].nome").asArray()
                .containsExactly("Adoração", "Conversão");
        MvcTestResult pagina = listar("size=2&page=1");
        assertThat(pagina).bodyJson().extractingPath("$.conteudo[*].titulo").asArray().containsExactly("Santo");
        assertThat(pagina).bodyJson().extractingPath("$.totalElementos").isEqualTo(3);
        assertThat(pagina).bodyJson().extractingPath("$.tamanho").isEqualTo(2);
        assertThat(listar("size=101")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    // Regra 6
    @Test
    void musicaDesativadaSomeDaBuscaPadrao() {
        String id = Repertorio.criarMusica(mvc, ministerio, "Ruah", "Amor e Adoração");

        assertThat(enviar(mvc.patch().uri("/api/v1/musicas/{id}/status", id), """
                {"ativa": false}
                """)).hasStatus(HttpStatus.OK).bodyJson().extractingPath("$.ativa").isEqualTo(false);

        assertThat(listar("")).bodyJson().extractingPath("$.totalElementos").isEqualTo(0);
        assertThat(listar("ativa=false")).bodyJson().extractingPath("$.conteudo[0].titulo").isEqualTo("Ruah");
    }

    // Regra 5
    @Test
    void excluirApagaAMusicaEOsVinculosComTemas() {
        String id = Ministeriados.campo(Repertorio.cadastrarMusica(mvc, ministerio, """
                {"titulo": "Ruah", "temaIds": [%s]}
                """.formatted(adoracao)), "$.id");

        assertThat(mvc.delete().uri("/api/v1/musicas/{id}", id).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/v1/musicas/{id}", id).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(jdbc.queryForObject("select count(*) from musica_tema where musica_id = ?", Integer.class,
                Long.valueOf(id))).isZero();
    }

    @Test
    void musicaInexistenteDa404() {
        assertThat(mvc.get().uri("/api/v1/musicas/{id}", INEXISTENTE).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.detail").isEqualTo("Música não encontrada.");
    }

    private MvcTestResult listar(String parametros) {
        return mvc.get().uri("/api/v1/musicas?" + parametros).header(TenantFilter.CABECALHO, ministerio).exchange();
    }

    private MvcTestResult enviar(MockMvcTester.MockMvcRequestBuilder requisicao, String corpo) {
        return requisicao.header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo)
                .exchange();
    }
}
