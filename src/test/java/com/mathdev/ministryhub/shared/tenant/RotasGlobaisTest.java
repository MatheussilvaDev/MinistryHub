package com.mathdev.ministryhub.shared.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RotasGlobaisTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/v1/ministerios",
            "/api/v1/ministerios/1",
            "/api/v1/ministerios/1/status",
            "/swagger-ui/index.html",
            "/v3/api-docs",
            "/v3/api-docs/swagger-config",
            "/actuator/health"})
    void rotasGlobais(String caminho) {
        assertThat(RotasGlobais.contem(caminho)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/v1/funcoes",
            "/api/v1/funcoes/1",
            "/api/v1/ministeriados",
            "/api/v1/ministeriosx",
            "/api/v1/escalas/ministerios",
            "/actuator/env"})
    void rotasQueNaoSaoGlobais(String caminho) {
        assertThat(RotasGlobais.contem(caminho)).isFalse();
    }
}
