package com.mathdev.ministryhub.repertorio.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Ministeriados;
import com.mathdev.ministryhub.support.Ministerios;
import com.mathdev.ministryhub.support.Repertorio;

/** Caso 5 da spec (tom por vocalista) e a regra 9 (excluir o ministeriado remove os tons dele). */
@AutoConfigureMockMvc
class TomVocalistaApiTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private String ministerio;
    private String musica;
    private String maria;
    private String paulo;

    @BeforeEach
    void criarMusicaEVocalistas() {
        ministerio = Ministerios.criar(mvc, "Ministério de Música");
        String voz = Repertorio.idPorNome(mvc, ministerio, "funcoes", "Voz");
        String violao = Repertorio.idPorNome(mvc, ministerio, "funcoes", "Violão");
        maria = Ministeriados.criar(mvc, ministerio, "Maria", Ministeriados.emailUnico("maria"), voz, violao);
        paulo = Ministeriados.criar(mvc, ministerio, "Paulo", Ministeriados.emailUnico("paulo"), violao);
        musica = Repertorio.criarMusica(mvc, ministerio, "Ruah", "Amor e Adoração");
    }

    @Test
    void definirTomCriaEDepoisAtualizaSemDuplicar() {
        MvcTestResult criado = Repertorio.definirTom(mvc, ministerio, musica, maria, "d");
        assertThat(criado).hasStatus(HttpStatus.OK);
        assertThat(criado).bodyJson().extractingPath("$.tonsVocalistas[0].ministeriadoId").asNumber()
                .satisfies(id -> assertThat(id.longValue()).isEqualTo(Long.parseLong(maria)));
        assertThat(criado).bodyJson().extractingPath("$.tonsVocalistas[0].nome").isEqualTo("Maria");
        assertThat(criado).bodyJson().extractingPath("$.tonsVocalistas[0].tom").isEqualTo("D");

        MvcTestResult atualizado = Repertorio.definirTom(mvc, ministerio, musica, maria, "C#m");
        assertThat(atualizado).hasStatus(HttpStatus.OK);
        assertThat(atualizado).bodyJson().extractingPath("$.tonsVocalistas[*].tom").asArray().containsExactly("C#m");
        assertThat(tonsNoBanco()).isEqualTo(1);
    }

    /**
     * Momentos e tons vinham na mesma consulta, e cada tom se repetia uma vez por momento na
     * resposta (produto cartesiano de duas coleções).
     */
    @Test
    void musicaComVariosMomentosNaoRepeteOsTons() {
        String entrada = Repertorio.idPorNome(mvc, ministerio, "momentos", "Entrada");
        String comunhao = Repertorio.idPorNome(mvc, ministerio, "momentos", "Comunhão");
        String final_ = Repertorio.idPorNome(mvc, ministerio, "momentos", "Final");
        String comMomentos = Ministeriados.campo(Repertorio.cadastrarMusica(mvc, ministerio,
                "{\"titulo\": \"Noite de Paz\", \"momentoIds\": [" + entrada + ", " + comunhao + ", "
                        + final_ + "]}"), "$.id");
        String joao = Ministeriados.criar(mvc, ministerio, "João", Ministeriados.emailUnico("joao"),
                Repertorio.idPorNome(mvc, ministerio, "funcoes", "Voz"));
        assertThat(Repertorio.definirTom(mvc, ministerio, comMomentos, maria, "D")).hasStatus(HttpStatus.OK);

        MvcTestResult segundo = Repertorio.definirTom(mvc, ministerio, comMomentos, joao, "G");
        assertThat(segundo).bodyJson().extractingPath("$.tonsVocalistas[*].tom").asArray()
                .containsExactlyInAnyOrder("D", "G");

        MvcTestResult lido = mvc.get().uri("/api/v1/musicas/{id}", comMomentos)
                .header(TenantFilter.CABECALHO, ministerio)
                .exchange();
        assertThat(lido).bodyJson().extractingPath("$.tonsVocalistas[*].tom").asArray()
                .containsExactlyInAnyOrder("D", "G");
        assertThat(lido).bodyJson().extractingPath("$.momentos").asArray().hasSize(3);
    }

    @Test
    void ministeriadoSemFuncaoDeVozDa409() {
        assertThat(Repertorio.definirTom(mvc, ministerio, musica, paulo, "D"))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail").isEqualTo("Este ministeriado não tem função de voz.");
        assertThat(tonsNoBanco()).isZero();
    }

    @Test
    void ministeriadoInativoDa409() {
        assertThat(mvc.patch().uri("/api/v1/ministeriados/{id}/status", maria)
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"INATIVO\"}"))
                .hasStatus(HttpStatus.OK);

        assertThat(Repertorio.definirTom(mvc, ministerio, musica, maria, "D"))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail").isEqualTo("Ministeriado inativo não pode ter tom definido.");
    }

    @Test
    void tomInvalidoDa400() {
        assertThat(Repertorio.definirTom(mvc, ministerio, musica, maria, "H"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.errors.tom").isNotNull();
    }

    @Test
    void ministeriadoInexistenteDa404() {
        assertThat(Repertorio.definirTom(mvc, ministerio, musica, "999999999", "D"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.detail").isEqualTo("Ministeriado não encontrado.");
    }

    @Test
    void removerTomDa204EDepois404() {
        assertThat(Repertorio.definirTom(mvc, ministerio, musica, maria, "D")).hasStatus(HttpStatus.OK);

        assertThat(removerTom()).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(tonsNoBanco()).isZero();
        assertThat(removerTom())
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.detail").isEqualTo("Este ministeriado não tem tom nesta música.");
    }

    @Test
    void excluirAMusicaApagaOsTons() {
        assertThat(Repertorio.definirTom(mvc, ministerio, musica, maria, "D")).hasStatus(HttpStatus.OK);

        assertThat(mvc.delete().uri("/api/v1/musicas/{id}", musica).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(tonsNoBanco()).isZero();
    }

    // Regra 9
    @Test
    void excluirOMinisteriadoApagaOsTonsDeleEMantemAMusica() {
        assertThat(Repertorio.definirTom(mvc, ministerio, musica, maria, "D")).hasStatus(HttpStatus.OK);

        assertThat(mvc.delete().uri("/api/v1/ministeriados/{id}", maria).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(tonsNoBanco()).isZero();
        assertThat(mvc.get().uri("/api/v1/musicas/{id}", musica).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.tonsVocalistas").asArray().isEmpty();
    }

    private MvcTestResult removerTom() {
        return mvc.delete().uri("/api/v1/musicas/{id}/tons/{ministeriadoId}", musica, maria)
                .header(TenantFilter.CABECALHO, ministerio)
                .exchange();
    }

    private int tonsNoBanco() {
        return jdbc.queryForObject("select count(*) from tom_vocalista where musica_id = ?", Integer.class,
                Long.valueOf(musica));
    }
}
