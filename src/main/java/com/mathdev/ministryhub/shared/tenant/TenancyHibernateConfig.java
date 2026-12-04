package com.mathdev.ministryhub.shared.tenant;

import org.hibernate.cfg.MultiTenancySettings;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Registra o {@link MinisterioTenantResolver} no Hibernate. */
@Configuration
public class TenancyHibernateConfig {

    @Bean
    HibernatePropertiesCustomizer tenantIdentifierResolver(MinisterioTenantResolver resolver) {
        return propriedades -> propriedades.put(MultiTenancySettings.MULTI_TENANT_IDENTIFIER_RESOLVER, resolver);
    }
}
