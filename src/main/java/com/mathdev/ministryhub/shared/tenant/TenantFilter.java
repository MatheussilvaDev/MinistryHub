package com.mathdev.ministryhub.shared.tenant;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.mathdev.ministryhub.shared.api.ApiPaths;
import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

/**
 * Define o ministério (tenant) de cada requisição a partir do cabeçalho {@code X-Ministerio-Id}.
 *
 * <p>Só atua nas rotas por ministério: tudo sob {@code /api/v1}, menos as {@link RotasGlobais}.
 * Nessas rotas, o cabeçalho é obrigatório e precisa ser um inteiro positivo; o ministério ainda
 * passa pelo {@link MinisterioAcessoVerificador}. O {@link TenantContext} é limpo ao fim de
 * toda requisição, para nada vazar para a próxima que usar a mesma thread.
 *
 * <p>Os erros não são escritos aqui: o filtro roda antes do Spring MVC, então repassa a exceção
 * ao {@link HandlerExceptionResolver} do MVC, que chega ao {@code GlobalExceptionHandler} e
 * devolve o mesmo {@code ProblemDetail} do resto da API.
 *
 * <p>Quando o login existir, o ministério passa a vir do token, e só este filtro muda.
 */
@Component
public class TenantFilter extends OncePerRequestFilter {

    public static final String CABECALHO = "X-Ministerio-Id";

    private final MinisterioAcessoVerificador verificador;
    private final HandlerExceptionResolver resolvedorDeErros;

    public TenantFilter(
            MinisterioAcessoVerificador verificador,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolvedorDeErros) {
        this.verificador = verificador;
        this.resolvedorDeErros = resolvedorDeErros;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String caminho = request.getRequestURI().substring(request.getContextPath().length());
        boolean rotaDaApi = caminho.startsWith(ApiPaths.PREFIXO + "/");
        return !rotaDaApi || RotasGlobais.contem(caminho);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        Long ministerioId;
        try {
            ministerioId = lerCabecalho(request.getHeader(CABECALHO));
            verificador.verificar(ministerioId, TipoAcesso.doMetodo(request.getMethod()));
        } catch (CabecalhoMinisterioInvalidoException | RecursoNaoEncontradoException | RegraNegocioException ex) {
            resolvedorDeErros.resolveException(request, response, null, ex);
            return;
        }

        TenantContext.definir(ministerioId);
        try {
            chain.doFilter(request, response);
        } finally {
            TenantContext.limpar();
        }
    }

    static Long lerCabecalho(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new CabecalhoMinisterioInvalidoException("Cabeçalho " + CABECALHO + " é obrigatório.");
        }
        try {
            long id = Long.parseLong(valor);
            if (id > 0) {
                return id;
            }
        } catch (NumberFormatException ex) {
            // Cai na mensagem abaixo, a mesma de um número menor ou igual a zero.
        }
        throw new CabecalhoMinisterioInvalidoException(
                "Cabeçalho " + CABECALHO + " deve ser um número inteiro positivo.");
    }
}
