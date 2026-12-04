package com.mathdev.ministryhub.funcao.application;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.funcao.domain.FuncoesPadrao;
import com.mathdev.ministryhub.ministerio.domain.MinisterioCriado;
import com.mathdev.ministryhub.shared.tenant.GravacaoNoMinisterio;

/**
 * Cria as {@link FuncoesPadrao} quando um ministério é criado, na mesma transação: se falhar,
 * o ministério também não é criado. Por que a gravação precisa de {@link GravacaoNoMinisterio},
 * e não do repositório, está explicado lá.
 *
 * <p>{@code MANDATORY}: o evento só faz sentido dentro da transação que criou o ministério.
 */
@Component
class FuncoesPadraoListener {

    private final GravacaoNoMinisterio gravacao;

    FuncoesPadraoListener(GravacaoNoMinisterio gravacao) {
        this.gravacao = gravacao;
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void criarFuncoesPadrao(MinisterioCriado evento) {
        gravacao.gravar(evento.ministerioId(), FuncoesPadrao.novas());
    }
}
