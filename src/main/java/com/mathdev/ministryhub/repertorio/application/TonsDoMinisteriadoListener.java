package com.mathdev.ministryhub.repertorio.application;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.ministeriado.domain.MinisteriadoSeraExcluido;
import com.mathdev.ministryhub.repertorio.infra.TomVocalistaRepository;

/**
 * Remove os tons por vocalista do ministeriado que vai ser excluído, na mesma transação. Sem
 * isto, a FK de {@code tom_vocalista} barraria a exclusão (409).
 *
 * <p>Aqui o ministério da sessão já é o da requisição (a exclusão é uma rota por ministério),
 * então o repositório comum serve.
 */
@Component
class TonsDoMinisteriadoListener {

    private final TomVocalistaRepository tons;

    TonsDoMinisteriadoListener(TomVocalistaRepository tons) {
        this.tons = tons;
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void removerTons(MinisteriadoSeraExcluido evento) {
        tons.excluirDoMinisteriado(evento.ministeriadoId());
    }
}
