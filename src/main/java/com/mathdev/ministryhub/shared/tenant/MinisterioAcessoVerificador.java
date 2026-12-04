package com.mathdev.ministryhub.shared.tenant;

/**
 * Confere se o ministério informado no cabeçalho pode ser usado nesta requisição.
 *
 * <p>Fica em {@code shared} como uma porta: quem implementa de verdade é o módulo
 * {@code ministerio} ({@code MinisterioAcessoVerificadorPorStatus}), que conhece a tabela
 * {@code ministerio}. Assim {@code shared} não depende de nenhuma feature.
 */
public interface MinisterioAcessoVerificador {

    /**
     * Retorna normalmente se o acesso é permitido.
     *
     * @throws com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException se o ministério não existe (404)
     * @throws com.mathdev.ministryhub.shared.domain.RegraNegocioException se o acesso não é permitido,
     *         por exemplo escrita em ministério inativo (409)
     */
    void verificar(Long ministerioId, TipoAcesso acesso);
}
