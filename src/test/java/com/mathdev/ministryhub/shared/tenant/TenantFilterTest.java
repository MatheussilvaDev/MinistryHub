package com.mathdev.ministryhub.shared.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mathdev.ministryhub.shared.api.ProblemType;
import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

/**
 * Testa o {@link TenantFilter} na camada web, com controllers que só existem no teste e
 * devolvem o ministério que encontraram no {@link TenantContext}. O verificador de acesso é
 * um mock, para simular ministério inexistente ou inativo sem banco.
 */
@WebMvcTest(TenantFilterTest.ControllerDeTeste.class)
@Import(TenantFilterTest.ControllerDeTeste.class)
class TenantFilterTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private MinisterioAcessoVerificador verificador;

    @AfterEach
    void limparContexto() {
        TenantContext.limpar();
    }

    @Test
    void cabecalhoValidoDefineOMinisterioDaRequisicao() {
        MvcTestResult resultado = mvc.get().uri("/api/v1/teste-tenant").header(TenantFilter.CABECALHO, "7").exchange();

        assertThat(resultado).hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.ministerioId").isEqualTo(7);
        verify(verificador).verificar(7L, TipoAcesso.LEITURA);
    }

    @Test
    void metodoDeEscritaEVerificadoComoEscrita() {
        MvcTestResult resultado = mvc.post().uri("/api/v1/teste-tenant").header(TenantFilter.CABECALHO, "7").exchange();

        assertThat(resultado).hasStatus(HttpStatus.OK);
        verify(verificador).verificar(7L, TipoAcesso.ESCRITA);
    }

    @Test
    void semCabecalhoDevolve400() {
        MvcTestResult resultado = mvc.get().uri("/api/v1/teste-tenant").exchange();

        assertProblema(resultado, ProblemType.REQUISICAO_INVALIDA);
        assertThat(resultado).bodyJson().extractingPath("$.detail")
                .isEqualTo("Cabeçalho X-Ministerio-Id é obrigatório.");
        verifyNoInteractions(verificador);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "0", "-5", "1.5", "99999999999999999999"})
    void cabecalhoQueNaoEUmIdPositivoDevolve400(String valor) {
        MvcTestResult resultado = mvc.get().uri("/api/v1/teste-tenant").header(TenantFilter.CABECALHO, valor).exchange();

        assertProblema(resultado, ProblemType.REQUISICAO_INVALIDA);
        assertThat(resultado).bodyJson().extractingPath("$.detail")
                .isEqualTo("Cabeçalho X-Ministerio-Id deve ser um número inteiro positivo.");
        verifyNoInteractions(verificador);
    }

    @Test
    void ministerioInexistenteDevolve404SemChegarAoController() {
        doThrow(new RecursoNaoEncontradoException("Ministério não encontrado."))
                .when(verificador).verificar(anyLong(), any());

        MvcTestResult resultado = mvc.get().uri("/api/v1/teste-tenant").header(TenantFilter.CABECALHO, "7").exchange();

        assertProblema(resultado, ProblemType.NAO_ENCONTRADO);
        assertThat(resultado).bodyJson().extractingPath("$.detail").isEqualTo("Ministério não encontrado.");
    }

    @Test
    void acessoNegadoPeloVerificadorDevolve409() {
        doThrow(new RegraNegocioException("Ministério inativo não aceita alterações."))
                .when(verificador).verificar(anyLong(), any());

        MvcTestResult resultado = mvc.post().uri("/api/v1/teste-tenant").header(TenantFilter.CABECALHO, "7").exchange();

        assertProblema(resultado, ProblemType.CONFLITO);
    }

    @Test
    void rotaGlobalIgnoraOCabecalho() {
        MvcTestResult resultado = mvc.get().uri("/api/v1/ministerios/teste-tenant")
                .header(TenantFilter.CABECALHO, "7").exchange();

        assertThat(resultado).hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.ministerioId").isNull();
        verifyNoInteractions(verificador);
    }

    @Test
    void rotaGlobalNaoExigeOCabecalho() {
        assertThat(mvc.get().uri("/api/v1/ministerios/teste-tenant")).hasStatus(HttpStatus.OK);
    }

    @Test
    void contextoELimpoAoFimDaRequisicaoMesmoComErroNoController() {
        MvcTestResult resultado = mvc.get().uri("/api/v1/teste-tenant/erro").header(TenantFilter.CABECALHO, "7").exchange();

        assertThat(resultado).hasStatus(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(TenantContext.atual()).isEmpty();
    }

    private static void assertProblema(MvcTestResult resultado, ProblemType tipo) {
        assertThat(resultado).hasStatus(tipo.status());
        assertThat(resultado).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(resultado).bodyJson().extractingPath("$.type").isEqualTo(tipo.type().toString());
        assertThat(resultado).bodyJson().extractingPath("$.title").isEqualTo(tipo.title());
    }

    record ContextoAtual(Long ministerioId) {

        static ContextoAtual agora() {
            return new ContextoAtual(TenantContext.atual().orElse(null));
        }
    }

    @RestController
    static class ControllerDeTeste {

        @GetMapping("/teste-tenant")
        ContextoAtual ler() {
            return ContextoAtual.agora();
        }

        @PostMapping("/teste-tenant")
        ContextoAtual escrever() {
            return ContextoAtual.agora();
        }

        @GetMapping("/teste-tenant/erro")
        ContextoAtual erro() {
            throw new IllegalStateException("falha no controller");
        }

        @GetMapping("/ministerios/teste-tenant")
        ContextoAtual rotaGlobal() {
            return ContextoAtual.agora();
        }
    }
}
