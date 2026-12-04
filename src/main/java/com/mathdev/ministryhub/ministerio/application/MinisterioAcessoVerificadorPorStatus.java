package com.mathdev.ministryhub.ministerio.application;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.ministerio.domain.StatusMinisterio;
import com.mathdev.ministryhub.ministerio.infra.MinisterioRepository;
import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;
import com.mathdev.ministryhub.shared.tenant.MinisterioAcessoVerificador;
import com.mathdev.ministryhub.shared.tenant.TipoAcesso;

/**
 * Implementação real da porta {@link MinisterioAcessoVerificador}, chamada pelo
 * {@code TenantFilter} uma vez por requisição em rota por ministério:
 *
 * <ul>
 *   <li>ministério inexistente: 404;</li>
 *   <li>ministério inativo: leitura segue (o histórico continua acessível), escrita dá 409;</li>
 *   <li>ministério ativo: segue.</li>
 * </ul>
 *
 * <p>Fica no módulo {@code ministerio}, que conhece a tabela; {@code shared} só conhece a interface.
 * A consulta busca só o status pelo id. Cache fica para depois, se uma medição pedir.
 */
@Component
class MinisterioAcessoVerificadorPorStatus implements MinisterioAcessoVerificador {

    private final MinisterioRepository repositorio;

    MinisterioAcessoVerificadorPorStatus(MinisterioRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    @Transactional(readOnly = true)
    public void verificar(Long ministerioId, TipoAcesso acesso) {
        StatusMinisterio status = repositorio.buscarStatus(ministerioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Ministério não encontrado."));

        if (status == StatusMinisterio.INATIVO && acesso == TipoAcesso.ESCRITA) {
            throw new RegraNegocioException("Ministério inativo não aceita alterações.");
        }
    }
}
