package com.mathdev.ministryhub.repertorio.application;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.ministerio.domain.MinisterioCriado;
import com.mathdev.ministryhub.repertorio.domain.MomentosPadrao;
import com.mathdev.ministryhub.shared.tenant.GravacaoNoMinisterio;

/**
 * Cria os {@link MomentosPadrao} quando um ministério é criado, na mesma transação, como o
 * {@code FuncoesPadraoListener} faz com as funções. Fica no módulo {@code repertorio} para que
 * {@code funcao} não precise conhecer os momentos.
 */
@Component
class MomentosPadraoListener {

    private final GravacaoNoMinisterio gravacao;

    MomentosPadraoListener(GravacaoNoMinisterio gravacao) {
        this.gravacao = gravacao;
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void criarMomentosPadrao(MinisterioCriado evento) {
        gravacao.gravar(evento.ministerioId(), MomentosPadrao.novos());
    }
}
