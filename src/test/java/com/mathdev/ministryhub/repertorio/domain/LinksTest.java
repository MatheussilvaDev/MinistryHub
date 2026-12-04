package com.mathdev.ministryhub.repertorio.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LinksTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "https://www.cifraclub.com.br/ministerio-amor-e-adoracao/ruah/",
            "http://exemplo.com",
            "HTTPS://www.youtube.com/watch?v=abc123&t=30s",
            "https://exemplo.com/cifra#refrao"})
    void aceitaHttpEHttps(String link) {
        assertThat(Links.ehHttp(link)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "ftp://exemplo.com/arquivo",
            "javascript:alert(1)",
            "www.cifraclub.com.br",
            "/musicas/1",
            "https://",
            "https://exemplo.com/com espaço",
            "não é link"})
    void recusaOutrosEsquemasESemHost(String link) {
        assertThat(Links.ehHttp(link)).isFalse();
    }
}
