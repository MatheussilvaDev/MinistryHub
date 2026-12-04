package com.mathdev.ministryhub.shared.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;
import com.mathdev.ministryhub.shared.tenant.TenantFilter;

/**
 * Verifica o formato das respostas de erro usando um controller que só existe no teste.
 * Como ele fica no pacote da aplicação, também recebe o prefixo {@code /api/v1}.
 *
 * <p>O {@link TenantFilter} fica fora deste teste, que é só sobre o formato dos erros;
 * o filtro tem o próprio teste ({@code TenantFilterTest}).
 */
@WebMvcTest(controllers = GlobalExceptionHandlerTest.ControllerDeTeste.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = TenantFilter.class))
@Import(GlobalExceptionHandlerTest.ControllerDeTeste.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void corpoInvalidoDevolve400DeValidacaoComOsCampos() {
        MvcTestResult resultado = mvc.post().uri("/api/v1/teste")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nome": "", "email": "nao-e-email"}
                        """)
                .exchange();

        assertProblema(resultado, ProblemType.VALIDACAO, "/api/v1/teste");
        assertThat(resultado).bodyJson().extractingPath("$.errors")
                .asMap()
                .containsOnlyKeys("nome", "email");
    }

    @Test
    void parametroForaDoLimiteDevolve400DeValidacao() {
        MvcTestResult resultado = mvc.get().uri("/api/v1/teste/pagina?tamanho=500").exchange();

        assertProblema(resultado, ProblemType.VALIDACAO, "/api/v1/teste/pagina");
        assertThat(resultado).bodyJson().extractingPath("$.errors").asMap().containsOnlyKeys("tamanho");
    }

    @Test
    void jsonMalFormadoDevolve400DeRequisicaoInvalida() {
        MvcTestResult resultado = mvc.post().uri("/api/v1/teste")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ isto não é json")
                .exchange();

        assertProblema(resultado, ProblemType.REQUISICAO_INVALIDA, "/api/v1/teste");
        assertThat(resultado).bodyJson().extractingPath("$.detail")
                .isEqualTo("O corpo da requisição está ausente ou não é um JSON válido.");
    }

    @Test
    void parametroComTipoErradoDevolve400DeRequisicaoInvalida() {
        MvcTestResult resultado = mvc.get().uri("/api/v1/teste/abc").exchange();

        assertProblema(resultado, ProblemType.REQUISICAO_INVALIDA, "/api/v1/teste/abc");
        assertThat(resultado).bodyJson().extractingPath("$.detail").isEqualTo("O valor 'abc' não é válido para 'id'.");
    }

    @Test
    void recursoNaoEncontradoDevolve404() {
        MvcTestResult resultado = mvc.get().uri("/api/v1/teste/404").exchange();

        assertProblema(resultado, ProblemType.NAO_ENCONTRADO, "/api/v1/teste/404");
        assertThat(resultado).bodyJson().extractingPath("$.detail").isEqualTo("Recurso 404 não encontrado.");
    }

    @Test
    void rotaInexistenteDevolve404() {
        MvcTestResult resultado = mvc.get().uri("/api/v1/nao-existe").exchange();

        assertProblema(resultado, ProblemType.NAO_ENCONTRADO, "/api/v1/nao-existe");
        assertThat(resultado).bodyJson().extractingPath("$.detail").isEqualTo("A rota solicitada não existe.");
    }

    @Test
    void controllerSemPrefixoNaoResponde() {
        assertThat(mvc.get().uri("/teste/1")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void regraDeNegocioDevolve409() {
        MvcTestResult resultado = mvc.get().uri("/api/v1/teste/409").exchange();

        assertProblema(resultado, ProblemType.CONFLITO, "/api/v1/teste/409");
        assertThat(resultado).bodyJson().extractingPath("$.detail").isEqualTo("Já existe uma função com esse nome.");
    }

    @Test
    void violacaoDeUnicidadeNoBancoDevolve409() {
        assertProblema(mvc.get().uri("/api/v1/teste/unicidade").exchange(), ProblemType.CONFLITO, "/api/v1/teste/unicidade");
    }

    @Test
    void violacaoDeChaveEstrangeiraNoBancoDevolve409() {
        MvcTestResult resultado = mvc.get().uri("/api/v1/teste/chave-estrangeira").exchange();

        assertProblema(resultado, ProblemType.CONFLITO, "/api/v1/teste/chave-estrangeira");
        assertThat(resultado).bodyJson().extractingPath("$.detail")
                .isEqualTo("O registro está vinculado a outros dados.");
    }

    @Test
    void outraViolacaoDeIntegridadeDevolve500() {
        assertProblema(mvc.get().uri("/api/v1/teste/nao-nulo").exchange(), ProblemType.ERRO_INTERNO, "/api/v1/teste/nao-nulo");
    }

    @Test
    void erroInesperadoDevolve500SemExporDetalhesInternos() {
        MvcTestResult resultado = mvc.get().uri("/api/v1/teste/500").exchange();

        assertProblema(resultado, ProblemType.ERRO_INTERNO, "/api/v1/teste/500");
        assertThat(resultado).bodyText().doesNotContain("segredo interno");
    }

    private static void assertProblema(MvcTestResult resultado, ProblemType tipo, String path) {
        assertThat(resultado).hasStatus(tipo.status());
        assertThat(resultado).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(resultado).bodyJson().extractingPath("$.type").isEqualTo(tipo.type().toString());
        assertThat(resultado).bodyJson().extractingPath("$.title").isEqualTo(tipo.title());
        assertThat(resultado).bodyJson().extractingPath("$.status").isEqualTo(tipo.status().value());
        assertThat(resultado).bodyJson().extractingPath("$.instance").isEqualTo(path);
    }

    record PedidoDeTeste(@NotBlank String nome, @Email String email) {
    }

    @RestController
    @RequestMapping("/teste")
    static class ControllerDeTeste {

        @PostMapping
        Map<String, String> criar(@Valid @RequestBody PedidoDeTeste pedido) {
            return Map.of("nome", pedido.nome());
        }

        @GetMapping("/pagina")
        Map<String, Integer> pagina(@RequestParam @Max(100) int tamanho) {
            return Map.of("tamanho", tamanho);
        }

        @GetMapping("/{id}")
        Map<String, Long> buscar(@PathVariable Long id) {
            return switch (id.intValue()) {
                case 404 -> throw new RecursoNaoEncontradoException("Recurso 404 não encontrado.");
                case 409 -> throw new RegraNegocioException("Já existe uma função com esse nome.");
                case 500 -> throw new IllegalStateException("segredo interno");
                default -> Map.of("id", id);
            };
        }

        @GetMapping("/unicidade")
        void unicidade() {
            SQLException causa = new SQLException("duplicate key value violates unique constraint", "23505");
            throw new DataIntegrityViolationException("could not execute statement", causa);
        }

        @GetMapping("/chave-estrangeira")
        void chaveEstrangeira() {
            SQLException causa = new SQLException("update or delete violates foreign key constraint", "23503");
            throw new DataIntegrityViolationException("could not execute statement", causa);
        }

        @GetMapping("/nao-nulo")
        void naoNulo() {
            SQLException causa = new SQLException("null value violates not-null constraint", "23502");
            throw new DataIntegrityViolationException("could not execute statement", causa);
        }
    }
}
