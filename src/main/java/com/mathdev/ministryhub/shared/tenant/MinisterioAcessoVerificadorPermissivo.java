package com.mathdev.ministryhub.shared.tenant;

import org.springframework.stereotype.Component;

/**
 * Implementação provisória que aceita qualquer ministério.
 *
 * <p>A tabela {@code ministerio} só existe a partir da etapa 3, que remove esta classe e
 * passa a devolver 404 para ministério inexistente e 409 para escrita em ministério inativo.
 */
@Component
class MinisterioAcessoVerificadorPermissivo implements MinisterioAcessoVerificador {

    @Override
    public void verificar(Long ministerioId, TipoAcesso acesso) {
        // Aceita todos até a etapa 3.
    }
}
