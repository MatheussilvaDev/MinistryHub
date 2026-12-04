package com.mathdev.ministryhub.funcao.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.mathdev.ministryhub.shared.api.ProblemType;
import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Funcoes;
import com.mathdev.ministryhub.support.Ministerios;

/**
 * Rotas de {@code /api/v1/funcoes} contra o PostgreSQL real. Os números seguem os casos da spec;
 * o caso 1 está em {@code FuncoesPadraoTest}, o 5 com função em uso em {@code FuncaoEmUsoTest}
 * e o 6 em {@code FuncaoIsolamentoTest}.
 *
 * <p>Cada teste cria o próprio ministério, que já nasce com as funções padrão (Voz, Violão...).
 */
@AutoConfigureMockMvc
class FuncaoApiTest extends AbstractIntegrationTest {

    private static final String INEXISTENTE = "999999999";

    @Autowired
    private MockMvcTester mvc;

    private String ministerio;

    @BeforeEach
    void criarMinisterio() {
        ministerio = Ministerios.criar(mvc, "Ministério de Música");
    }

    // 2
    @Test
    void criarDevolve201ComLocationEOGetDevolveAMesmaFuncao() {
        MvcTestResult criada = enviar(mvc.post().uri("/api/v1/funcoes"), """
                {"nome": "  Cajón  ", "tipo": "INSTRUMENTO"}
                """);

        assertThat(criada).hasStatus(HttpStatus.CREATED);
        assertThat(criada).bodyJson().extractingPath("$.nome").isEqualTo("Cajón");
        assertThat(criada).bodyJson().extractingPath("$.tipo").isEqualTo("INSTRUMENTO");
        assertThat(criada).bodyJson().extractingPath("$.ativa").isEqualTo(true);
        assertThat(criada).bodyJson().doesNotHavePath("$.ministerioId");

        String location = criada.getResponse().getHeader(HttpHeaders.LOCATION);
        assertThat(location).matches("http://localhost/api/v1/funcoes/\\d+");

        assertThat(mvc.get().uri(location).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.OK)
                .bodyJson().isStrictlyEqualTo(corpo(criada));
    }

    @Test
    void nomeDuplicadoComCaixaEEspacosDiferentesDevolve409() {
        MvcTestResult resultado = enviar(mvc.post().uri("/api/v1/funcoes"), """
                {"nome": " voz ", "tipo": "VOZ"}
                """);

        assertConflito(resultado, "Já existe uma função com este nome.");
    }

    // 3
    @Test
    void mesmoNomeEmMinisteriosDiferentesEPermitido() {
        String outro = Ministerios.criar(mvc, "Outro ministério");

        String daqui = Funcoes.criar(mvc, ministerio, "Cajón", "INSTRUMENTO");
        String dali = Funcoes.criar(mvc, outro, "Cajón", "INSTRUMENTO");

        assertThat(daqui).isNotEqualTo(dali);
    }

    @Test
    void listarDevolveTodasOrdenadasPorNome() {
        Funcoes.criar(mvc, ministerio, "Acordeom", "INSTRUMENTO");

        assertThat(mvc.get().uri("/api/v1/funcoes").header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$[*].nome").asArray()
                .containsExactly("Acordeom", "Baixo", "Bateria", "Guitarra", "Teclado", "Violão", "Voz");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "a", " a "})
    void nomeVazioOuCurtoDemaisDevolve400ComErroNoCampoNome(String nome) {
        assertValidacao(enviar(mvc.post().uri("/api/v1/funcoes"),
                "{\"nome\": \"" + nome + "\", \"tipo\": \"OUTRO\"}"), "nome");
    }

    @Test
    void nomeComMaisDe60CaracteresDevolve400() {
        assertValidacao(enviar(mvc.post().uri("/api/v1/funcoes"),
                "{\"nome\": \"" + "a".repeat(61) + "\", \"tipo\": \"OUTRO\"}"), "nome");
    }

    @Test
    void tipoAusenteDevolve400ComErroNoCampoTipo() {
        assertValidacao(enviar(mvc.post().uri("/api/v1/funcoes"), """
                {"nome": "Projeção"}
                """), "tipo");
    }

    @Test
    void tipoForaDoEnumDevolve400() {
        assertThat(enviar(mvc.post().uri("/api/v1/funcoes"), """
                {"nome": "Projeção", "tipo": "TECNICO"}
                """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.type").isEqualTo(ProblemType.REQUISICAO_INVALIDA.type().toString());
    }

    @Test
    void alterarTrocaNomeETipo() {
        String id = Funcoes.criar(mvc, ministerio, "Som", "INSTRUMENTO");

        MvcTestResult resultado = enviar(mvc.put().uri("/api/v1/funcoes/{id}", id), """
                {"nome": "Mesa de som", "tipo": "OUTRO"}
                """);

        assertThat(resultado).hasStatus(HttpStatus.OK);
        assertThat(resultado).bodyJson().extractingPath("$.nome").isEqualTo("Mesa de som");
        assertThat(resultado).bodyJson().extractingPath("$.tipo").isEqualTo("OUTRO");
        assertThat(mvc.get().uri("/api/v1/funcoes/{id}", id).header(TenantFilter.CABECALHO, ministerio))
                .bodyJson().extractingPath("$.nome").isEqualTo("Mesa de som");
    }

    @Test
    void alterarParaONomeDeOutraFuncaoDevolve409() {
        String id = Funcoes.criar(mvc, ministerio, "Som", "INSTRUMENTO");

        assertConflito(enviar(mvc.put().uri("/api/v1/funcoes/{id}", id), """
                {"nome": "TECLADO", "tipo": "INSTRUMENTO"}
                """), "Já existe uma função com este nome.");
    }

    @Test
    void alterarMantendoOProprioNomeComOutraCaixaEPermitido() {
        String id = Funcoes.criar(mvc, ministerio, "Som", "INSTRUMENTO");

        assertThat(enviar(mvc.put().uri("/api/v1/funcoes/{id}", id), """
                {"nome": "SOM", "tipo": "OUTRO"}
                """))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.nome").isEqualTo("SOM");
    }

    // 4
    @Test
    void desativarEReativarComFiltroPorAtiva() {
        String id = Funcoes.criar(mvc, ministerio, "Cajón", "INSTRUMENTO");

        assertThat(alterarStatus(id, false))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.ativa").isEqualTo(false);
        assertThat(listar("?ativa=false")).bodyJson().extractingPath("$[*].nome").asArray().containsExactly("Cajón");
        assertThat(listar("?ativa=true")).bodyJson().extractingPath("$[*].nome").asArray().doesNotContain("Cajón");
        assertThat(listar("")).bodyJson().extractingPath("$[*].nome").asArray().contains("Cajón");

        assertThat(alterarStatus(id, true))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.ativa").isEqualTo(true);
        assertThat(listar("?ativa=false")).bodyJson().extractingPath("$").asArray().isEmpty();
    }

    @Test
    void filtroAtivaComValorInvalidoDevolve400() {
        assertThat(listar("?ativa=talvez"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.type").isEqualTo(ProblemType.REQUISICAO_INVALIDA.type().toString());
    }

    @Test
    void statusSemAtivaDevolve400ComErroNoCampoAtiva() {
        String id = Funcoes.criar(mvc, ministerio, "Cajón", "INSTRUMENTO");

        assertValidacao(enviar(mvc.patch().uri("/api/v1/funcoes/{id}/status", id), "{}"), "ativa");
    }

    // 5 (sem uso; com uso em FuncaoEmUsoTest)
    @Test
    void excluirFuncaoSemUsoDevolve204EElaSome() {
        String id = Funcoes.criar(mvc, ministerio, "Cajón", "INSTRUMENTO");

        assertThat(mvc.delete().uri("/api/v1/funcoes/{id}", id).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/v1/funcoes/{id}", id).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void idInexistenteDevolve404EmTodasAsRotas() {
        assertNaoEncontrado(mvc.get().uri("/api/v1/funcoes/{id}", INEXISTENTE)
                .header(TenantFilter.CABECALHO, ministerio).exchange());
        assertNaoEncontrado(enviar(mvc.put().uri("/api/v1/funcoes/{id}", INEXISTENTE), """
                {"nome": "Cajón", "tipo": "INSTRUMENTO"}
                """));
        assertNaoEncontrado(enviar(mvc.patch().uri("/api/v1/funcoes/{id}/status", INEXISTENTE), """
                {"ativa": false}
                """));
        assertNaoEncontrado(mvc.delete().uri("/api/v1/funcoes/{id}", INEXISTENTE)
                .header(TenantFilter.CABECALHO, ministerio).exchange());
    }

    // 7
    @Test
    void ministerioInativoLeMasNaoCriaFuncao() {
        Ministerios.inativar(mvc, ministerio);

        assertThat(listar("")).hasStatus(HttpStatus.OK);
        assertConflito(enviar(mvc.post().uri("/api/v1/funcoes"), """
                {"nome": "Cajón", "tipo": "INSTRUMENTO"}
                """), "Ministério inativo não aceita alterações.");
    }

    @Test
    void semCabecalhoDevolve400() {
        assertThat(mvc.get().uri("/api/v1/funcoes"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.type").isEqualTo(ProblemType.REQUISICAO_INVALIDA.type().toString());
    }

    private MvcTestResult enviar(MockMvcTester.MockMvcRequestBuilder requisicao, String json) {
        return requisicao.header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .exchange();
    }

    private MvcTestResult listar(String filtro) {
        return mvc.get().uri("/api/v1/funcoes" + filtro).header(TenantFilter.CABECALHO, ministerio).exchange();
    }

    private MvcTestResult alterarStatus(String id, boolean ativa) {
        return enviar(mvc.patch().uri("/api/v1/funcoes/{id}/status", id), "{\"ativa\": " + ativa + "}");
    }

    private static String corpo(MvcTestResult resultado) {
        return new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private static void assertValidacao(MvcTestResult resultado, String campo) {
        assertThat(resultado).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(resultado).bodyJson().extractingPath("$.type").isEqualTo(ProblemType.VALIDACAO.type().toString());
        assertThat(resultado).bodyJson().extractingPath("$.errors").asMap().containsOnlyKeys(campo);
    }

    private static void assertConflito(MvcTestResult resultado, String detail) {
        assertThat(resultado).hasStatus(HttpStatus.CONFLICT);
        assertThat(resultado).bodyJson().extractingPath("$.type").isEqualTo(ProblemType.CONFLITO.type().toString());
        assertThat(resultado).bodyJson().extractingPath("$.detail").isEqualTo(detail);
    }

    private static void assertNaoEncontrado(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(resultado).bodyJson().extractingPath("$.type").isEqualTo(ProblemType.NAO_ENCONTRADO.type().toString());
        assertThat(resultado).bodyJson().extractingPath("$.detail").isEqualTo("Função não encontrada.");
    }
}
