package com.mathdev.ministryhub.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import com.mathdev.ministryhub.shared.tenant.TenantFilter;

/** Cria funções pela API nos testes de integração, como {@link Ministerios} faz com ministérios. */
public final class Funcoes {

    private Funcoes() {
    }

    /** Cria a função no ministério informado e devolve o id dela como texto. */
    public static String criar(MockMvcTester mvc, String ministerio, String nome, String tipo) {
        MvcTestResult resultado = mvc.post().uri("/api/v1/funcoes")
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\": \"" + nome + "\", \"tipo\": \"" + tipo + "\"}")
                .exchange();

        assertThat(resultado).hasStatus(HttpStatus.CREATED);
        String corpo = new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        Number id = JsonPath.read(corpo, "$.id");
        return String.valueOf(id.longValue());
    }
}
