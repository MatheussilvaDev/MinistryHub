package com.mathdev.ministryhub.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

/**
 * Cria ministérios pela API nos testes de integração. Os ids vêm do banco (identity) e o
 * container é compartilhado entre as classes, então os testes usam o id devolvido, nunca um fixo.
 */
public final class Ministerios {

    private Ministerios() {
    }

    /** Cria um ministério ativo e devolve o id já como texto, pronto para o cabeçalho {@code X-Ministerio-Id}. */
    public static String criar(MockMvcTester mvc, String nome) {
        MvcTestResult resultado = mvc.post().uri("/api/v1/ministerios")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\": \"" + nome + "\"}")
                .exchange();

        assertThat(resultado).hasStatus(HttpStatus.CREATED);
        String corpo = new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        Number id = JsonPath.read(corpo, "$.id");
        return String.valueOf(id.longValue());
    }

    public static void inativar(MockMvcTester mvc, String id) {
        assertThat(mvc.patch().uri("/api/v1/ministerios/{id}/status", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"status": "INATIVO"}
                        """))
                .hasStatus(HttpStatus.OK);
    }
}
