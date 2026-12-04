package com.mathdev.ministryhub.shared.infra;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.mathdev.ministryhub.shared.api.ProblemType;
import com.mathdev.ministryhub.shared.tenant.RotasGlobais;
import com.mathdev.ministryhub.shared.tenant.TenantFilter;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponse;

/**
 * Documentação OpenAPI ({@code /v3/api-docs}, Swagger UI em {@code /swagger-ui.html}).
 *
 * <p>Cada controller descreve as próprias rotas com {@code @Operation}. O que vale para a API
 * inteira fica aqui, num lugar só, para não repetir anotações em 45 métodos:
 * <ul>
 *   <li>o cabeçalho {@code X-Ministerio-Id}, acrescentado a toda rota por ministério (as que não
 *       estão em {@link RotasGlobais}, a mesma regra do {@link TenantFilter});</li>
 *   <li>as respostas de erro em {@code ProblemDetail} (400, 404 e 409), com exemplos.</li>
 * </ul>
 */
@Configuration
public class OpenApiConfig {

    static final String PARAMETRO_MINISTERIO = "XMinisterioId";
    static final String SCHEMA_PROBLEMA = "ProblemDetail";
    static final String RESPOSTA_400 = "RequisicaoInvalida";
    static final String RESPOSTA_404 = "NaoEncontrado";
    static final String RESPOSTA_409 = "Conflito";

    /**
     * A ordem em que os grupos aparecem no Swagger UI: a do fluxo de uso, e não a ordem em que o
     * springdoc encontra os controllers. As descrições ficam no {@code @Tag} de cada controller.
     */
    private static final List<String> ORDEM_DAS_TAGS = List.of(
            "Ministérios", "Funções", "Ministeriados", "Momentos litúrgicos", "Músicas", "Escalas");

    private static final String MEDIA_PROBLEMA = "application/problem+json";

    private static final String DESCRICAO = """
            API do MinistryHub: ministérios, funções, ministeriados, repertório e escalas.

            **Ministério da requisição.** Toda rota fora de `/ministerios` pertence a um ministério \
            e exige o cabeçalho `X-Ministerio-Id`. Sem ele, ou com um valor que não é inteiro \
            positivo, a resposta é 400; com um ministério que não existe, 404; e escrita em \
            ministério inativo, 409. Comece criando um ministério em `POST /ministerios`.

            **Erros.** Sempre em `application/problem+json` (RFC 9457). Trate pelo `type` \
            (`urn:ministryhub:problem:validacao`, `requisicao-invalida`, `nao-encontrado`, \
            `conflito`, `erro-interno`), não pelo texto do `detail`. Erros de validação trazem \
            `errors`, com a mensagem de cada campo.

            **Sem autenticação.** O login vem depois do MVP 1. Não exponha esta API na internet \
            sem uma proteção na frente.
            """;

    @Bean
    OpenAPI documentacaoDaApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("MinistryHub API")
                        .version("v1")
                        .description(DESCRICAO))
                .components(new Components()
                        .addParameters(PARAMETRO_MINISTERIO, parametroMinisterio())
                        .addSchemas(SCHEMA_PROBLEMA, schemaProblema())
                        .addResponses(RESPOSTA_400, resposta400())
                        .addResponses(RESPOSTA_404, resposta404())
                        .addResponses(RESPOSTA_409, resposta409()));
    }

    @Bean
    OpenApiCustomizer gruposNaOrdemDeUso() {
        return openApi -> openApi.getTags()
                .sort(Comparator.comparingInt(tag -> ORDEM_DAS_TAGS.indexOf(tag.getName())));
    }

    /**
     * Acrescenta o cabeçalho e as respostas de erro a cada operação. A regra das respostas segue
     * o que a API faz:
     * <ul>
     *   <li>400: rota por ministério (cabeçalho), ou com corpo, parâmetro ou id no caminho;</li>
     *   <li>404: rota por ministério (ministério inexistente), ou com id no caminho;</li>
     *   <li>409: escrita em rota por ministério (ministério inativo e regras de negócio).</li>
     * </ul>
     */
    @Bean
    OpenApiCustomizer cabecalhoEErrosPadrao() {
        return openApi -> openApi.getPaths().forEach((caminho, item) -> {
            boolean porMinisterio = !RotasGlobais.contem(caminho);
            boolean comIdNoCaminho = caminho.contains("{");
            item.readOperationsMap().forEach((metodo, operacao) -> {
                boolean escrita = metodo != PathItem.HttpMethod.GET;
                if (porMinisterio) {
                    comCabecalhoMinisterio(operacao);
                }
                if (porMinisterio || comIdNoCaminho || temEntrada(operacao)) {
                    responder(operacao, "400", RESPOSTA_400);
                }
                if (porMinisterio || comIdNoCaminho) {
                    responder(operacao, "404", RESPOSTA_404);
                }
                if (porMinisterio && escrita) {
                    responder(operacao, "409", RESPOSTA_409);
                }
            });
        });
    }

    /** O cabeçalho vai antes dos outros parâmetros, por ser o primeiro a preencher. */
    private static void comCabecalhoMinisterio(Operation operacao) {
        List<Parameter> parametros = new ArrayList<>();
        parametros.add(new Parameter().$ref(PARAMETRO_MINISTERIO));
        if (operacao.getParameters() != null) {
            parametros.addAll(operacao.getParameters());
        }
        operacao.setParameters(parametros);
    }

    private static boolean temEntrada(Operation operacao) {
        return operacao.getRequestBody() != null
                || (operacao.getParameters() != null && !operacao.getParameters().isEmpty());
    }

    /** Não sobrescreve uma resposta que o controller já descreveu. */
    private static void responder(Operation operacao, String status, String referencia) {
        operacao.getResponses().computeIfAbsent(status, s -> new ApiResponse().$ref(referencia));
    }

    private static Parameter parametroMinisterio() {
        return new HeaderParameter()
                .name(TenantFilter.CABECALHO)
                .required(true)
                .description("Id do ministério da requisição, devolvido por `POST /ministerios`. "
                        + "Até o login, é assim que a API sabe de qual ministério são os dados.")
                .schema(new IntegerSchema().format("int64").minimum(BigDecimal.ONE))
                .example(1);
    }

    private static Schema<?> schemaProblema() {
        return new ObjectSchema()
                .description("Erro no formato RFC 9457.")
                .addProperty("type", new StringSchema()
                        .description("Identificador estável do tipo de erro.")
                        .example(ProblemType.CONFLITO.type().toString()))
                .addProperty("title", new StringSchema().example(ProblemType.CONFLITO.title()))
                .addProperty("status", new IntegerSchema().example(409))
                .addProperty("detail", new StringSchema()
                        .description("Mensagem para o usuário, em português.")
                        .example("Já existe uma função com este nome."))
                .addProperty("instance", new StringSchema().example("/api/v1/funcoes"))
                .addProperty("errors", new ObjectSchema()
                        .description("Só em erro de validação: a mensagem de cada campo inválido.")
                        .additionalProperties(new StringSchema()));
    }

    private static ApiResponse resposta400() {
        Map<String, Object> validacao = problema(ProblemType.VALIDACAO,
                "Um ou mais campos estão inválidos.", "/api/v1/funcoes");
        validacao.put("errors", Map.of("nome", "Nome é obrigatório."));
        return respostaDeErro("Requisição inválida: corpo ou parâmetro inválido, ou cabeçalho "
                        + "`X-Ministerio-Id` ausente ou inválido.",
                exemplo("validacao", "Campo inválido", validacao),
                exemplo("cabecalho", "Cabeçalho ausente", problema(ProblemType.REQUISICAO_INVALIDA,
                        "Cabeçalho X-Ministerio-Id é obrigatório.", "/api/v1/funcoes")));
    }

    private static ApiResponse resposta404() {
        return respostaDeErro("Recurso não encontrado. Um registro de outro ministério também dá 404, "
                        + "assim como um `X-Ministerio-Id` de ministério que não existe.",
                exemplo("naoEncontrado", "Não encontrado", problema(ProblemType.NAO_ENCONTRADO,
                        "Função não encontrada.", "/api/v1/funcoes/999")));
    }

    private static ApiResponse resposta409() {
        return respostaDeErro("Conflito com uma regra de negócio, ou escrita em ministério inativo.",
                exemplo("regra", "Regra de negócio", problema(ProblemType.CONFLITO,
                        "A escala precisa de pelo menos um integrante para ser publicada.",
                        "/api/v1/escalas/1/publicar")),
                exemplo("ministerioInativo", "Ministério inativo", problema(ProblemType.CONFLITO,
                        "Ministério inativo não aceita alterações.", "/api/v1/funcoes")));
    }

    /** Em {@link LinkedHashMap} para os campos do exemplo saírem na ordem da RFC 9457. */
    private static Map<String, Object> problema(ProblemType tipo, String detail, String instance) {
        Map<String, Object> problema = new LinkedHashMap<>();
        problema.put("type", tipo.type().toString());
        problema.put("title", tipo.title());
        problema.put("status", tipo.status().value());
        problema.put("detail", detail);
        problema.put("instance", instance);
        return problema;
    }

    private record ExemploNomeado(String nome, Example exemplo) {
    }

    private static ExemploNomeado exemplo(String nome, String resumo, Map<String, Object> valor) {
        return new ExemploNomeado(nome, new Example().summary(resumo).value(valor));
    }

    private static ApiResponse respostaDeErro(String descricao, ExemploNomeado... exemplos) {
        MediaType media = new MediaType().schema(new Schema<>().$ref(SCHEMA_PROBLEMA));
        for (ExemploNomeado exemplo : exemplos) {
            media.addExamples(exemplo.nome(), exemplo.exemplo());
        }
        return new ApiResponse()
                .description(descricao)
                .content(new Content().addMediaType(MEDIA_PROBLEMA, media));
    }
}
