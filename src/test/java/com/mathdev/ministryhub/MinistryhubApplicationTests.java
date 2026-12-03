package com.mathdev.ministryhub;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.mathdev.ministryhub.support.AbstractIntegrationTest;

@AutoConfigureMockMvc
class MinistryhubApplicationTests extends AbstractIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MockMvcTester mvc;

    @Test
    void contextoSobeComAsMigrationsDoFlywayAplicadas() {
        Integer migrationsComSucesso = jdbc.queryForObject(
                "select count(*) from flyway_schema_history where success", Integer.class);
        assertThat(migrationsComSucesso).isPositive();

        // V1__extensoes.sql instala a extensão unaccent.
        assertThat(jdbc.queryForObject("select unaccent('Ministério Maranathá')", String.class))
                .isEqualTo("Ministerio Maranatha");
    }

    @Test
    void healthDoActuatorRespondeUp() {
        assertThat(mvc.get().uri("/actuator/health"))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.status").isEqualTo("UP");
    }

    @Test
    void documentacaoOpenApiEstaDisponivel() {
        assertThat(mvc.get().uri("/v3/api-docs")).hasStatus(HttpStatus.OK);
        assertThat(mvc.get().uri("/swagger-ui.html")).hasStatus3xxRedirection();
    }
}
