package com.mathdev.ministryhub.shared.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class MinisterioTenantResolverTest {

    private final MinisterioTenantResolver resolver = new MinisterioTenantResolver();

    @AfterEach
    void limparContexto() {
        TenantContext.limpar();
    }

    @Test
    void devolveOMinisterioDoContexto() {
        TenantContext.definir(42L);

        assertThat(resolver.resolveCurrentTenantIdentifier()).isEqualTo(42L);
    }

    @Test
    void semMinisterioNoContextoDevolveOSentinela() {
        assertThat(resolver.resolveCurrentTenantIdentifier()).isEqualTo(MinisterioTenantResolver.SENTINELA);
    }

    @Test
    void depoisDeLimparOContextoVoltaAoSentinela() {
        TenantContext.definir(42L);
        TenantContext.limpar();

        assertThat(resolver.resolveCurrentTenantIdentifier()).isEqualTo(-1L);
    }

    @Test
    void nuncaUsaOModoRoot() {
        assertThat(resolver.isRoot(42L)).isFalse();
        assertThat(resolver.isRoot(MinisterioTenantResolver.SENTINELA)).isFalse();
    }

    @Test
    void validaSessoesJaAbertas() {
        assertThat(resolver.validateExistingCurrentSessions()).isTrue();
    }
}
