package com.mathdev.ministryhub.shared.api;

import java.net.URI;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;
import com.mathdev.ministryhub.shared.tenant.CabecalhoMinisterioInvalidoException;

/**
 * Converte exceções em respostas {@link ProblemDetail}, seguindo a tabela de {@link ProblemType}.
 *
 * <p>As exceções padrão do Spring MVC (corpo ilegível, parâmetro com tipo errado, cabeçalho
 * ausente, rota inexistente...) são tratadas pela classe base; aqui só ajustamos o
 * {@code type} e o {@code title} delas em {@link #handleExceptionInternal}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Código SQLSTATE do PostgreSQL para violação de restrição única. */
    private static final String SQLSTATE_UNIQUE_VIOLATION = "23505";

    /** Código SQLSTATE do PostgreSQL para violação de chave estrangeira. */
    private static final String SQLSTATE_FOREIGN_KEY_VIOLATION = "23503";

    private static final URI SEM_TIPO = URI.create("about:blank");

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ProblemDetail handleRecursoNaoEncontrado(RecursoNaoEncontradoException ex) {
        return ProblemType.NAO_ENCONTRADO.toProblem(ex.getMessage());
    }

    @ExceptionHandler(RegraNegocioException.class)
    ProblemDetail handleRegraNegocio(RegraNegocioException ex) {
        return ProblemType.CONFLITO.toProblem(ex.getMessage());
    }

    /** Lançada pelo {@code TenantFilter}, antes de a requisição chegar a um controller. */
    @ExceptionHandler(CabecalhoMinisterioInvalidoException.class)
    ProblemDetail handleCabecalhoMinisterioInvalido(CabecalhoMinisterioInvalidoException ex) {
        return ProblemType.REQUISICAO_INVALIDA.toProblem(ex.getMessage());
    }

    /**
     * Rede de segurança para as regras que o serviço já confere antes de gravar:
     * <ul>
     *   <li>unicidade: se duas requisições concorrentes passarem pela verificação, o banco barra a segunda;</li>
     *   <li>chave estrangeira: excluir um registro que outro ainda referencia (por exemplo, uma função
     *       vinculada a um ministeriado) é barrado pelo {@code ON DELETE RESTRICT}.</li>
     * </ul>
     * As duas viram 409 com mensagem genérica; a mensagem específica vem da checagem do serviço.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        String sqlState = sqlState(ex);
        if (SQLSTATE_UNIQUE_VIOLATION.equals(sqlState)) {
            return ProblemType.CONFLITO.toProblem("Já existe um registro com esses dados.");
        }
        if (SQLSTATE_FOREIGN_KEY_VIOLATION.equals(sqlState)) {
            return ProblemType.CONFLITO.toProblem("O registro está vinculado a outros dados.");
        }
        return erroInterno(ex);
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleInesperada(Exception ex) {
        return erroInterno(ex);
    }

    /** Bean Validation no corpo da requisição ({@code @Valid @RequestBody}). */
    @Override
    protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(erro -> errors.putIfAbsent(erro.getField(), erro.getDefaultMessage()));

        return respostaDeValidacao(errors, ex, headers, request);
    }

    /** Bean Validation em parâmetros do método ({@code @RequestParam @Max(100)}, por exemplo). */
    @Override
    protected @Nullable ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

        Map<String, String> errors = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(resultado -> {
            String parametro = resultado.getMethodParameter().getParameterName();
            resultado.getResolvableErrors().stream().findFirst()
                    .ifPresent(erro -> errors.putIfAbsent(parametro, erro.getDefaultMessage()));
        });

        return respostaDeValidacao(errors, ex, headers, request);
    }

    /**
     * Ponto por onde passam todas as respostas montadas pela classe base. Os erros padrão do
     * Spring chegam sem {@code type} (equivale a {@code about:blank}); trocamos pelo tipo da
     * nossa tabela conforme o status. As mensagens em português do {@code detail} desses erros
     * ficam em {@code messages.properties}.
     */
    @Override
    protected @Nullable ResponseEntity<Object> handleExceptionInternal(
            Exception ex, @Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {

        ResponseEntity<Object> resposta = super.handleExceptionInternal(ex, body, headers, statusCode, request);

        if (resposta != null && resposta.getBody() instanceof ProblemDetail problem && semTipo(problem)) {
            tipoPorStatus(statusCode).ifPresent(tipo -> tipo.aplicarEm(problem));
        }
        return resposta;
    }

    private ResponseEntity<Object> respostaDeValidacao(
            Map<String, String> errors, Exception ex, HttpHeaders headers, WebRequest request) {

        ProblemDetail problem = ProblemType.VALIDACAO.toProblem("Um ou mais campos estão inválidos.");
        problem.setProperty("errors", errors);
        return super.handleExceptionInternal(ex, problem, headers, ProblemType.VALIDACAO.status(), request);
    }

    private ProblemDetail erroInterno(Exception ex) {
        log.error("Erro não tratado", ex);
        return ProblemType.ERRO_INTERNO.toProblem("Ocorreu um erro inesperado. Tente novamente mais tarde.");
    }

    private static Optional<ProblemType> tipoPorStatus(HttpStatusCode status) {
        if (status.value() == 400) {
            return Optional.of(ProblemType.REQUISICAO_INVALIDA);
        }
        if (status.value() == 404) {
            return Optional.of(ProblemType.NAO_ENCONTRADO);
        }
        if (status.is5xxServerError()) {
            return Optional.of(ProblemType.ERRO_INTERNO);
        }
        // 405, 406, 415...: mantém o "about:blank" e o título padrão do Spring.
        return Optional.empty();
    }

    private static boolean semTipo(ProblemDetail problem) {
        return problem.getType() == null || SEM_TIPO.equals(problem.getType());
    }

    /** O SQLSTATE da primeira {@link SQLException} na cadeia de causas, ou {@code null} se não houver. */
    private static @Nullable String sqlState(Throwable ex) {
        for (Throwable causa = ex; causa != null; causa = causa.getCause()) {
            if (causa instanceof SQLException sql && sql.getSQLState() != null) {
                return sql.getSQLState();
            }
        }
        return null;
    }
}
