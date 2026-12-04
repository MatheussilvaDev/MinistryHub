package com.mathdev.ministryhub.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import com.mathdev.ministryhub.shared.tenant.TenantFilter;

/**
 * Monta escalas pela API nos testes de integração. As datas são relativas a agora, para que a
 * escala seja futura (e editável) qualquer que seja o dia em que o teste roda.
 */
public final class Escalas {

    private static final ZoneOffset BRASILIA = ZoneOffset.ofHours(-3);

    private Escalas() {
    }

    /** Daqui a {@code dias} dias, às {@code hora} horas de Brasília, em ISO-8601 com offset. */
    public static String daquiA(int dias, int hora) {
        return OffsetDateTime.now(BRASILIA).truncatedTo(ChronoUnit.DAYS).plusDays(dias).withHour(hora).toString();
    }

    public static MvcTestResult cadastrar(MockMvcTester mvc, String ministerio, String corpo) {
        return mvc.post().uri("/api/v1/escalas")
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo)
                .exchange();
    }

    /** Cria a escala e devolve o id dela como texto. */
    public static String criar(MockMvcTester mvc, String ministerio, String titulo, String inicio, String fim) {
        MvcTestResult resultado = cadastrar(mvc, ministerio, """
                {"titulo": "%s", "inicio": "%s", "fim": "%s"}
                """.formatted(titulo, inicio, fim));
        assertThat(resultado).hasStatus(HttpStatus.CREATED);
        return Ministeriados.campo(resultado, "$.id");
    }

    /** Uma escala de duas horas, daqui a {@code dias} dias às 19h. */
    public static String criar(MockMvcTester mvc, String ministerio, String titulo, int dias) {
        return criar(mvc, ministerio, titulo, daquiA(dias, 19), daquiA(dias, 21));
    }

    public static MvcTestResult adicionar(
            MockMvcTester mvc, String ministerio, String escala, String ministeriado, String... funcaoIds) {
        return mvc.post().uri("/api/v1/escalas/{id}/integrantes", escala)
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ministeriadoId\": %s, \"funcaoIds\": [%s]}"
                        .formatted(ministeriado, String.join(", ", funcaoIds)))
                .exchange();
    }

    /** Escala o ministeriado e devolve o id do integrante (não do ministeriado) como texto. */
    public static String adicionarIntegrante(
            MockMvcTester mvc, String ministerio, String escala, String ministeriado, String... funcaoIds) {
        MvcTestResult resultado = adicionar(mvc, ministerio, escala, ministeriado, funcaoIds);
        assertThat(resultado).hasStatus(HttpStatus.OK);
        String corpo = new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        List<Number> ids = JsonPath.read(corpo, "$.integrantes[?(@.ministeriadoId == " + ministeriado + ")].id");
        return String.valueOf(ids.getFirst().longValue());
    }

    /** {@code corpo} é a lista JSON, por exemplo {@code [{"musicaId": 1}]}. */
    public static MvcTestResult definirMusicas(MockMvcTester mvc, String ministerio, String escala, String corpo) {
        return mvc.put().uri("/api/v1/escalas/{id}/musicas", escala)
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo)
                .exchange();
    }

    public static MvcTestResult publicar(MockMvcTester mvc, String ministerio, String escala) {
        return mvc.post().uri("/api/v1/escalas/{id}/publicar", escala)
                .header(TenantFilter.CABECALHO, ministerio)
                .exchange();
    }

    public static MvcTestResult buscar(MockMvcTester mvc, String ministerio, String escala) {
        return mvc.get().uri("/api/v1/escalas/{id}", escala)
                .header(TenantFilter.CABECALHO, ministerio)
                .exchange();
    }
}
