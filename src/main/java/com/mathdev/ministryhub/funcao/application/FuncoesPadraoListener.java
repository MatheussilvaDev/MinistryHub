package com.mathdev.ministryhub.funcao.application;

import jakarta.persistence.EntityManager;

import org.hibernate.Session;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.funcao.domain.FuncoesPadrao;
import com.mathdev.ministryhub.ministerio.domain.MinisterioCriado;

/**
 * Cria as {@link FuncoesPadrao} quando um ministério é criado, na mesma transação: se falhar,
 * o ministério também não é criado.
 *
 * <p><b>Por que uma sessão à parte.</b> A criação de ministério é uma rota global, então a
 * sessão do Hibernate da transação foi aberta com o tenant sentinela ({@code -1}), e o tenant de
 * uma sessão não muda depois de aberta. Gravando nela, as funções sairiam com
 * {@code ministerio_id = -1} (e a FK recusaria). Trocar o {@code TenantContext} aqui também não
 * adianta, pelo mesmo motivo.
 *
 * <p>Por isso abrimos uma sessão filha com {@code sessionWithOptions().connection()}, que usa a
 * <b>mesma conexão e a mesma transação</b> da sessão atual, mas com o tenant do ministério
 * recém-criado. O {@code flush} grava as funções antes de fechar a sessão filha; o commit (ou o
 * rollback) continua sendo o da transação do {@code MinisterioService}.
 *
 * <p>{@code MANDATORY}: o evento só faz sentido dentro da transação que criou o ministério.
 */
@Component
class FuncoesPadraoListener {

    private final EntityManager entityManager;

    FuncoesPadraoListener(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void criarFuncoesPadrao(MinisterioCriado evento) {
        Session sessaoAtual = entityManager.unwrap(Session.class);
        try (Session sessaoDoMinisterio = sessaoAtual.sessionWithOptions()
                .connection()
                .tenantIdentifier(evento.ministerioId())
                .openSession()) {
            FuncoesPadrao.novas().forEach(sessaoDoMinisterio::persist);
            sessaoDoMinisterio.flush();
        }
    }
}
