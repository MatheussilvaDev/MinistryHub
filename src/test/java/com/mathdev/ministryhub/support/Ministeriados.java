package com.mathdev.ministryhub.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import com.mathdev.ministryhub.shared.tenant.TenantFilter;

/**
 * Cadastra ministeriados pela API nos testes de integração.
 *
 * <p>A pessoa é global e identificada pelo e-mail, e o banco é compartilhado entre as classes:
 * um e-mail fixo seria reaproveitado de outro teste. Por isso os testes usam {@link #emailUnico}.
 */
public final class Ministeriados {

    private Ministeriados() {
    }

    /** Um e-mail que nenhum outro teste usa, por exemplo {@code maria-1a2b3c4d@exemplo.com}. */
    public static String emailUnico(String prefixo) {
        return prefixo + "-" + UUID.randomUUID().toString().substring(0, 8) + "@exemplo.com";
    }

    /** Corpo de {@code POST}/{@code PUT}, com o mesmo tipo em todas as funções. */
    public static String corpo(String nome, String email, String tipo, String... funcaoIds) {
        String funcoes = Arrays.stream(funcaoIds)
                .map(id -> "{\"funcaoId\": " + id + ", \"tipoMinisteriado\": \"" + tipo + "\"}")
                .collect(Collectors.joining(", "));
        return "{\"nome\": \"" + nome + "\", \"email\": \"" + email + "\", \"funcoes\": [" + funcoes + "]}";
    }

    public static MvcTestResult cadastrar(MockMvcTester mvc, String ministerio, String corpo) {
        return mvc.post().uri("/api/v1/ministeriados")
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo)
                .exchange();
    }

    /** Cadastra como {@code SERVO} nas funções informadas e devolve o id do ministeriado como texto. */
    public static String criar(MockMvcTester mvc, String ministerio, String nome, String email, String... funcaoIds) {
        MvcTestResult resultado = cadastrar(mvc, ministerio, corpo(nome, email, "SERVO", funcaoIds));
        assertThat(resultado).hasStatus(HttpStatus.CREATED);
        return campo(resultado, "$.id");
    }

    /** Um campo numérico do corpo da resposta, como texto. */
    public static String campo(MvcTestResult resultado, String caminho) {
        String corpo = new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        Number valor = JsonPath.read(corpo, caminho);
        return String.valueOf(valor.longValue());
    }
}
