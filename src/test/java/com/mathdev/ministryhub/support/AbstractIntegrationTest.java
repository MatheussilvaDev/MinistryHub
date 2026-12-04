package com.mathdev.ministryhub.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base dos testes de integração: sobe o contexto completo contra um PostgreSQL 17 real.
 *
 * <p>O container é estático e iniciado uma única vez, então é compartilhado por todas as
 * classes de teste da execução (o Spring também reaproveita o contexto entre elas).
 * O Testcontainers remove o container ao fim da JVM. {@link ServiceConnection} faz o
 * Spring Boot apontar o datasource para o container, sem precisar de propriedades.
 *
 * <p>O perfil {@code test} acrescenta as migrations de {@code db/migration-test}, com tabelas
 * que só existem nos testes (como a {@code nota_teste} do teste de isolamento).
 */
@SpringBootTest
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    static {
        POSTGRES.start();
    }
}
