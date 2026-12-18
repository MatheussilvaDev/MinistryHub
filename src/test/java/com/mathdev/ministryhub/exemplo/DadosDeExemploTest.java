package com.mathdev.ministryhub.exemplo;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;

/**
 * Com o perfil {@code exemplo}, os dados do protótipo já foram carregados quando o contexto
 * subiu. Os testes conferem pela API o que o app vai mostrar.
 */
@AutoConfigureMockMvc
@ActiveProfiles({"test", "exemplo"})
class DadosDeExemploTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DadosDeExemplo dados;

    private String ministerio;

    @BeforeEach
    void acharMinisterio() {
        ministerio = String.valueOf(jdbc.queryForObject(
                "select id from ministerio where nome = ?", Long.class, DadosDeExemplo.MINISTERIO));
    }

    @Test
    void carregaAsQuatroEscalasDoPrototipoAPartirDoProximoDomingo() {
        MvcTestResult escalas = get("/api/v1/escalas");

        assertThat(escalas).hasStatus(HttpStatus.OK);
        assertThat(escalas).bodyJson().extractingPath("$.conteudo[*].titulo").isEqualTo(List.of(
                "Missa de domingo", "Missa de Natal", "Missa de domingo", "Vigília de Ano Novo"));
        assertThat(escalas).bodyJson().extractingPath("$.conteudo[*].status").isEqualTo(List.of(
                "RASCUNHO", "PUBLICADA", "RASCUNHO", "RASCUNHO"));
    }

    @Test
    void aMissaDeDomingoTemCincoDeSeteConfirmadosSeisMusicasEOConflitoDoBruno() {
        String primeira = campo(get("/api/v1/escalas"), "$.conteudo[0].id");
        MvcTestResult escala = get("/api/v1/escalas/" + primeira);

        assertThat(escala).hasStatus(HttpStatus.OK);
        assertThat(escala).bodyJson().extractingPath("$.integrantes.length()").isEqualTo(7);
        assertThat(escala).bodyJson().extractingPath("$.integrantes[?(@.confirmacao == 'CONFIRMADO')]")
                .asArray().hasSize(5);
        assertThat(escala).bodyJson().extractingPath("$.integrantes[?(@.confirmacao == 'RECUSADO')].motivoRecusa")
                .isEqualTo(List.of("Viagem em família"));
        assertThat(escala).bodyJson().extractingPath("$.musicas.length()").isEqualTo(6);
        assertThat(escala).bodyJson().extractingPath("$.avisos[*].tipo").asArray()
                .contains("CONFLITO_HORARIO_OUTRO_MINISTERIO");
    }

    @Test
    void repertorioTemSeteMusicasAtivasEUmaDesativada() {
        assertThat(get("/api/v1/musicas")).bodyJson().extractingPath("$.totalElementos").isEqualTo(7);
        assertThat(get("/api/v1/musicas?ativa=false")).bodyJson().extractingPath("$.conteudo[*].titulo")
                .isEqualTo(List.of("Ao único"));
    }

    @Test
    void carregarDeNovoNaoDuplicaOMinisterio() {
        Long id = dados.carregar();

        assertThat(String.valueOf(id)).isEqualTo(ministerio);
        assertThat(jdbc.queryForObject(
                "select count(*) from ministerio where nome = ?", Long.class, DadosDeExemplo.MINISTERIO))
                .isEqualTo(1L);
    }

    private MvcTestResult get(String uri) {
        return mvc.get().uri(uri).header(TenantFilter.CABECALHO, ministerio).exchange();
    }

    private static String campo(MvcTestResult resultado, String caminho) {
        String corpo = new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        Number valor = JsonPath.read(corpo, caminho);
        return String.valueOf(valor.longValue());
    }
}
