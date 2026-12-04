package com.mathdev.ministryhub.shared.tenant;

import java.util.List;

import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import com.mathdev.ministryhub.shared.api.ApiPaths;

/**
 * Rotas que <b>não</b> pertencem a um ministério e por isso não exigem o cabeçalho
 * {@code X-Ministerio-Id}. Toda outra rota sob {@code /api/v1} é por ministério.
 *
 * <p>A lista é explícita de propósito: uma rota nova é por ministério até alguém
 * acrescentá-la aqui. Mesmo que uma rota global toque uma entidade por ministério por engano,
 * o resolver devolve o sentinela e nenhuma linha vem (ver {@link MinisterioTenantResolver}).
 */
public final class RotasGlobais {

    private static final List<PathPattern> PADROES = List.of(
            padrao(ApiPaths.PREFIXO + "/ministerios/**"),
            padrao("/swagger-ui/**"),
            padrao("/v3/api-docs/**"),
            padrao("/actuator/health"));

    private RotasGlobais() {
    }

    /** {@code caminho} é o caminho da requisição sem o context path, por exemplo {@code /api/v1/funcoes/1}. */
    public static boolean contem(String caminho) {
        PathContainer container = PathContainer.parsePath(caminho);
        return PADROES.stream().anyMatch(padrao -> padrao.matches(container));
    }

    private static PathPattern padrao(String padrao) {
        return PathPatternParser.defaultInstance.parse(padrao);
    }
}
