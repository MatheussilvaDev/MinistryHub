package com.mathdev.ministryhub.shared.tenant;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.stereotype.Component;

/**
 * Diz ao Hibernate qual é o ministério da sessão que está sendo aberta.
 *
 * <p>O Hibernate usa esse valor para filtrar toda consulta de entidade com {@code @TenantId}
 * ({@code where ministerio_id = ?}) e para preencher o {@code ministerio_id} ao inserir.
 *
 * <p><b>Fechado por padrão:</b> sem ministério no {@link TenantContext}, devolve o
 * {@link #SENTINELA}, que não casa com nenhuma linha. Assim, um código que consulte uma
 * entidade por ministério fora de uma requisição por ministério recebe uma lista vazia,
 * e não os dados de todos. O modo "root" do Hibernate (enxergar todos os tenants) não é usado.
 */
@Component
public class MinisterioTenantResolver implements CurrentTenantIdentifierResolver<Long> {

    /** Id que nenhum ministério tem (os ids são gerados a partir de 1). */
    public static final Long SENTINELA = -1L;

    @Override
    public Long resolveCurrentTenantIdentifier() {
        return TenantContext.atual().orElse(SENTINELA);
    }

    /** Se uma sessão já aberta for reaproveitada, o Hibernate confere se o tenant ainda é o mesmo. */
    @Override
    public boolean validateExistingCurrentSessions() {
        return true;
    }

    @Override
    public boolean isRoot(Long ministerioId) {
        return false;
    }
}
