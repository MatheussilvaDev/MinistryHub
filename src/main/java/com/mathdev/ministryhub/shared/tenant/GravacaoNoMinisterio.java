package com.mathdev.ministryhub.shared.tenant;

import java.util.Collection;

import jakarta.persistence.EntityManager;

import org.hibernate.Session;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Grava entidades por ministério num ministério escolhido, dentro da transação em andamento.
 * Usada pelos ouvintes de {@code MinisterioCriado}, que criam os dados padrão do ministério novo
 * (funções na etapa 4, momentos litúrgicos na etapa 6).
 *
 * <p><b>Por que uma sessão à parte.</b> A criação de ministério é uma rota global, então a
 * sessão do Hibernate da transação foi aberta com o tenant sentinela ({@code -1}), e o tenant de
 * uma sessão não muda depois de aberta. Gravando nela, as entidades sairiam com
 * {@code ministerio_id = -1} (e a FK recusaria). Trocar o {@link TenantContext} aqui também não
 * adianta, pelo mesmo motivo.
 *
 * <p>Por isso abrimos uma sessão filha com {@code sessionWithOptions().connection()}, que usa a
 * <b>mesma conexão e a mesma transação</b> da sessão atual, mas com o tenant informado. O
 * {@code flush} grava as entidades antes de fechar a sessão filha; o commit (ou o rollback)
 * continua sendo o da transação de quem chamou. Não há modo root (ver ADR 0002).
 *
 * <p>{@code MANDATORY}: sem uma transação em andamento, a gravação não teria a quem pertencer.
 */
@Component
public class GravacaoNoMinisterio {

    private final EntityManager entityManager;

    GravacaoNoMinisterio(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void gravar(Long ministerioId, Collection<?> entidades) {
        Session sessaoAtual = entityManager.unwrap(Session.class);
        try (Session sessaoDoMinisterio = sessaoAtual.sessionWithOptions()
                .connection()
                .tenantIdentifier(ministerioId)
                .openSession()) {
            entidades.forEach(sessaoDoMinisterio::persist);
            sessaoDoMinisterio.flush();
        }
    }
}
