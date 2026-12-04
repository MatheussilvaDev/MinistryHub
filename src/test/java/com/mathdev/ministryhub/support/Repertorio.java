package com.mathdev.ministryhub.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import com.mathdev.ministryhub.shared.tenant.TenantFilter;

/** Cria e consulta músicas, momentos e funções pela API nos testes de integração do repertório. */
public final class Repertorio {

    private Repertorio() {
    }

    public static MvcTestResult cadastrarMusica(MockMvcTester mvc, String ministerio, String corpo) {
        return mvc.post().uri("/api/v1/musicas")
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo)
                .exchange();
    }

    /** Cadastra a música só com título e artista e devolve o id dela como texto. */
    public static String criarMusica(MockMvcTester mvc, String ministerio, String titulo, String artista) {
        MvcTestResult resultado = cadastrarMusica(mvc, ministerio,
                "{\"titulo\": \"" + titulo + "\", \"artista\": \"" + artista + "\"}");
        assertThat(resultado).hasStatus(HttpStatus.CREATED);
        return Ministeriados.campo(resultado, "$.id");
    }

    /** O id, como texto, do momento ou da função com o nome informado (ex.: os padrões "Comunhão" e "Voz"). */
    public static String idPorNome(MockMvcTester mvc, String ministerio, String recurso, String nome) {
        MvcTestResult resultado = mvc.get().uri("/api/v1/" + recurso)
                .header(TenantFilter.CABECALHO, ministerio)
                .exchange();
        assertThat(resultado).hasStatus(HttpStatus.OK);
        String corpo = new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        List<Number> ids = JsonPath.read(corpo, "$[?(@.nome == '" + nome + "')].id");
        assertThat(ids).as("%s com nome %s", recurso, nome).hasSize(1);
        return String.valueOf(ids.getFirst().longValue());
    }

    public static MvcTestResult definirTom(MockMvcTester mvc, String ministerio, String musica, String ministeriado,
            String tom) {
        return mvc.put().uri("/api/v1/musicas/{id}/tons/{ministeriadoId}", musica, ministeriado)
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"tom\": \"" + tom + "\"}")
                .exchange();
    }
}
