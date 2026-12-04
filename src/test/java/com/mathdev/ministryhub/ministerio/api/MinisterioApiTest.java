package com.mathdev.ministryhub.ministerio.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.mathdev.ministryhub.ministerio.domain.MinisterioCriado;
import com.mathdev.ministryhub.shared.api.ProblemType;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Ministerios;

/** Rotas de {@code /api/v1/ministerios} contra o PostgreSQL real. Os números seguem os casos da spec. */
@AutoConfigureMockMvc
@RecordApplicationEvents
class MinisterioApiTest extends AbstractIntegrationTest {

    private static final String INEXISTENTE = "999999999";

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private ApplicationEvents eventos;

    // 1
    @Test
    void criarDevolve201ComLocationEOGetDevolveOMesmoMinisterio() {
        MvcTestResult criado = mvc.post().uri("/api/v1/ministerios")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nome": "  Ministério Maranathá  "}
                        """)
                .exchange();

        assertThat(criado).hasStatus(HttpStatus.CREATED);
        assertThat(criado).bodyJson().extractingPath("$.nome").isEqualTo("Ministério Maranathá");
        assertThat(criado).bodyJson().extractingPath("$.status").isEqualTo("ATIVO");
        assertThat(criado).bodyJson().extractingPath("$.criadoEm").isNotNull();

        String location = criado.getResponse().getHeader(HttpHeaders.LOCATION);
        assertThat(location).matches("http://localhost/api/v1/ministerios/\\d+");

        assertThat(mvc.get().uri(location))
                .hasStatus(HttpStatus.OK)
                .bodyJson().isStrictlyEqualTo(corpo(criado));
    }

    // 2
    @Test
    void doisMinisteriosComOMesmoNomeSaoCriados() {
        String primeiro = Ministerios.criar(mvc, "Ministério de Música");
        String segundo = Ministerios.criar(mvc, "Ministério de Música");

        assertThat(primeiro).isNotEqualTo(segundo);
    }

    // 3
    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "a", " a "})
    void nomeVazioOuCurtoDemaisDevolve400ComErroNoCampoNome(String nome) {
        assertValidacaoDoNome(mvc.post().uri("/api/v1/ministerios")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\": \"" + nome + "\"}")
                .exchange());
    }

    @Test
    void nomeComMaisDe120CaracteresDevolve400() {
        assertValidacaoDoNome(mvc.post().uri("/api/v1/ministerios")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\": \"" + "a".repeat(121) + "\"}")
                .exchange());
    }

    @Test
    void nomeAusenteDevolve400() {
        assertValidacaoDoNome(mvc.post().uri("/api/v1/ministerios")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .exchange());
    }

    @Test
    void renomearComNomeInvalidoDevolve400ENaoAltera() {
        String id = Ministerios.criar(mvc, "Ministério de Música");

        assertValidacaoDoNome(mvc.put().uri("/api/v1/ministerios/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nome": ""}
                        """)
                .exchange());
        assertThat(mvc.get().uri("/api/v1/ministerios/{id}", id))
                .bodyJson().extractingPath("$.nome").isEqualTo("Ministério de Música");
    }

    @Test
    void renomearDevolve200ComONovoNome() {
        String id = Ministerios.criar(mvc, "Ministério de Música");

        MvcTestResult resultado = mvc.put().uri("/api/v1/ministerios/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nome": "Maranathá"}
                        """)
                .exchange();

        assertThat(resultado).hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.nome").isEqualTo("Maranathá");
        assertThat(mvc.get().uri("/api/v1/ministerios/{id}", id))
                .bodyJson().extractingPath("$.nome").isEqualTo("Maranathá");
    }

    // 4
    @Test
    void getDeIdInexistenteDevolve404() {
        assertNaoEncontrado(mvc.get().uri("/api/v1/ministerios/{id}", INEXISTENTE).exchange());
    }

    @Test
    void putDeIdInexistenteDevolve404() {
        assertNaoEncontrado(mvc.put().uri("/api/v1/ministerios/{id}", INEXISTENTE)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nome": "Maranathá"}
                        """)
                .exchange());
    }

    @Test
    void patchDeIdInexistenteDevolve404() {
        assertNaoEncontrado(mvc.patch().uri("/api/v1/ministerios/{id}/status", INEXISTENTE)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"status": "INATIVO"}
                        """)
                .exchange());
    }

    // 5
    @Test
    void inativarEReativar() {
        String id = Ministerios.criar(mvc, "Ministério de Música");

        assertThat(alterarStatus(id, "INATIVO"))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.status").isEqualTo("INATIVO");
        assertThat(mvc.get().uri("/api/v1/ministerios/{id}", id))
                .bodyJson().extractingPath("$.status").isEqualTo("INATIVO");

        assertThat(alterarStatus(id, "ATIVO"))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.status").isEqualTo("ATIVO");
        assertThat(mvc.get().uri("/api/v1/ministerios/{id}", id))
                .bodyJson().extractingPath("$.status").isEqualTo("ATIVO");
    }

    @Test
    void statusForaDoEnumDevolve400() {
        String id = Ministerios.criar(mvc, "Ministério de Música");

        assertThat(alterarStatus(id, "EXCLUIDO"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.type").isEqualTo(ProblemType.REQUISICAO_INVALIDA.type().toString());
    }

    @Test
    void statusAusenteDevolve400ComErroNoCampoStatus() {
        String id = Ministerios.criar(mvc, "Ministério de Música");

        MvcTestResult resultado = mvc.patch().uri("/api/v1/ministerios/{id}/status", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .exchange();

        assertThat(resultado).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.errors.status").isEqualTo("Status é obrigatório.");
    }

    // 8
    @Test
    void deleteNaoExisteEDevolve405() {
        String id = Ministerios.criar(mvc, "Ministério de Música");

        assertThat(mvc.delete().uri("/api/v1/ministerios/{id}", id)).hasStatus(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(mvc.get().uri("/api/v1/ministerios/{id}", id)).hasStatus(HttpStatus.OK);
    }

    @Test
    void naoHaListagemDeTodosOsMinisterios() {
        assertThat(mvc.get().uri("/api/v1/ministerios")).hasStatus(HttpStatus.METHOD_NOT_ALLOWED);
    }

    // 9
    @Test
    void criarPublicaMinisterioCriadoUmaVezComOIdDoNovoMinisterio() {
        String id = Ministerios.criar(mvc, "Ministério de Música");

        assertThat(eventos.stream(MinisterioCriado.class))
                .containsExactly(new MinisterioCriado(Long.valueOf(id)));
    }

    @Test
    void criacaoInvalidaNaoPublicaEvento() {
        mvc.post().uri("/api/v1/ministerios")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .exchange();

        assertThat(eventos.stream(MinisterioCriado.class)).isEmpty();
    }

    private MvcTestResult alterarStatus(String id, String status) {
        return mvc.patch().uri("/api/v1/ministerios/{id}/status", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"" + status + "\"}")
                .exchange();
    }

    private static String corpo(MvcTestResult resultado) {
        return new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private static void assertValidacaoDoNome(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(resultado).bodyJson().extractingPath("$.type").isEqualTo(ProblemType.VALIDACAO.type().toString());
        assertThat(resultado).bodyJson().extractingPath("$.errors").asMap().containsOnlyKeys("nome");
    }

    private static void assertNaoEncontrado(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(resultado).bodyJson().extractingPath("$.type").isEqualTo(ProblemType.NAO_ENCONTRADO.type().toString());
        assertThat(resultado).bodyJson().extractingPath("$.detail").isEqualTo("Ministério não encontrado.");
    }
}
