package com.mathdev.ministryhub.shared.infra;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;

/**
 * O documento OpenAPI ({@code /v3/api-docs}) que o Swagger UI mostra. Os testes olham o JSON
 * gerado, e não as anotações, para pegar também o que o {@link OpenApiConfig} acrescenta.
 *
 * <p>As rotas {@code /test/...} são do controller que só existe nos testes ({@code NotaTeste}) e
 * ficam de fora.
 */
@AutoConfigureMockMvc
class DocumentacaoDaApiTest extends AbstractIntegrationTest {

    private static final Map<String, String> CABECALHO = Map.of("$ref", "#/components/parameters/XMinisterioId");

    @Autowired
    private MockMvcTester mvc;

    private String documento;

    @BeforeEach
    void lerDocumento() throws Exception {
        MvcTestResult resposta = mvc.get().uri("/v3/api-docs").exchange();
        assertThat(resposta).hasStatus(HttpStatus.OK);
        documento = resposta.getResponse().getContentAsString();
    }

    @Test
    void todaRotaDaAplicacaoTemResumo() {
        Map<String, Map<String, Map<String, Object>>> caminhos = JsonPath.read(documento, "$.paths");

        caminhos.forEach((caminho, operacoes) -> {
            if (caminho.contains("/test/")) {
                return;
            }
            operacoes.forEach((metodo, operacao) -> assertThat(operacao.get("summary"))
                    .as("%s %s", metodo, caminho)
                    .isNotNull());
        });
    }

    @Test
    void rotaPorMinisterioDocumentaOCabecalhoEARotaGlobalNao() {
        List<Object> listarFuncoes = JsonPath.read(documento, "$.paths['/api/v1/funcoes'].get.parameters");
        List<Object> buscarMinisterio = JsonPath.read(documento, "$.paths['/api/v1/ministerios/{id}'].get.parameters");

        assertThat(listarFuncoes).first().isEqualTo(CABECALHO);
        assertThat(buscarMinisterio).doesNotContain(CABECALHO);
    }

    @Test
    void criacaoDocumenta201EmVezDe200() {
        Map<String, Object> respostas = JsonPath.read(documento, "$.paths['/api/v1/funcoes'].post.responses");

        assertThat(respostas).containsKey("201").doesNotContainKey("200");
    }

    @Test
    void camposDeRecordSaoObrigatoriosMenosOsNullable() {
        List<String> obrigatoriosDaEscala = JsonPath.read(documento, "$.components.schemas.EscalaResponse.required");
        List<String> tiposDoLocal = JsonPath.read(documento, "$.components.schemas.EscalaResponse.properties.local.type");
        List<String> obrigatoriosDaMusica = JsonPath.read(documento,
                "$.components.schemas.MusicaDaEscalaRequest.required");

        assertThat(obrigatoriosDaEscala).contains("id", "titulo", "inicio", "integrantes", "avisos")
                .doesNotContain("local", "observacoes");
        assertThat(tiposDoLocal).containsExactlyInAnyOrder("string", "null");
        assertThat(obrigatoriosDaMusica).containsExactly("musicaId");
    }

    @Test
    void errosApontamParaRespostasProblemDetailComExemplos() {
        Map<String, Object> respostas = JsonPath.read(documento, "$.paths['/api/v1/funcoes'].post.responses");
        Map<String, Object> exemplos409 = JsonPath.read(documento,
                "$.components.responses.Conflito.content['application/problem+json'].examples");
        String tipo = JsonPath.read(documento,
                "$.components.responses.RequisicaoInvalida.content['application/problem+json']"
                        + ".examples.validacao.value.type");

        assertThat(respostas).containsKeys("400", "404", "409");
        assertThat(exemplos409).containsKeys("regra", "ministerioInativo");
        assertThat(tipo).isEqualTo("urn:ministryhub:problem:validacao");
    }
}
