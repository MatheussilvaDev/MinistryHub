package com.mathdev.ministryhub.repertorio.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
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

/**
 * Caso 8 da spec, o teste de isolamento obrigatório de {@code MomentoLiturgico}, {@code Musica}
 * e {@code TomVocalista}: o ministério B não lista, não lê, não altera, não desativa e não exclui
 * nada do A, e não consegue usar o momento, a música ou o ministeriado do A. Cada tentativa
 * recebe 404 (ou 409, quando o id vem no corpo), e o banco confere que nada mudou.
 */
@AutoConfigureMockMvc
class RepertorioIsolamentoTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private String a;
    private String b;
    private String momentoDoA;
    private String musicaDoA;
    private String vocalistaDoA;
    private String musicaDoB;
    private String vocalistaDoB;

    @BeforeEach
    void criarRepertorioDoAEDoB() {
        a = Ministerios.criar(mvc, "Ministério A");
        b = Ministerios.criar(mvc, "Ministério B");
        momentoDoA = Ministeriados.campo(enviar(a, mvc.post().uri("/api/v1/momentos"), """
                {"nome": "Abertura", "ordem": 0}
                """), "$.id");
        musicaDoA = Ministeriados.campo(Repertorio.cadastrarMusica(mvc, a, """
                {"titulo": "Ruah", "artista": "Amor e Adoração", "momentoIds": [%s]}
                """.formatted(momentoDoA)), "$.id");
        vocalistaDoA = Ministeriados.criar(mvc, a, "Maria", Ministeriados.emailUnico("maria"),
                Repertorio.idPorNome(mvc, a, "funcoes", "Voz"));
        assertThat(Repertorio.definirTom(mvc, a, musicaDoA, vocalistaDoA, "D")).hasStatus(HttpStatus.OK);

        musicaDoB = Repertorio.criarMusica(mvc, b, "Santo", "Shalom");
        vocalistaDoB = Ministeriados.criar(mvc, b, "Paulo", Ministeriados.emailUnico("paulo"),
                Repertorio.idPorNome(mvc, b, "funcoes", "Voz"));
    }

    // MomentoLiturgico

    @Test
    void ministerioBNaoListaNemLeOMomentoDoA() {
        assertThat(mvc.get().uri("/api/v1/momentos").header(TenantFilter.CABECALHO, b))
                .bodyJson().extractingPath("$[*].nome").asArray().hasSize(13).doesNotContain("Abertura");
        assertThat(mvc.get().uri("/api/v1/momentos/{id}", momentoDoA).header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void ministerioBNaoAlteraNaoDesativaENaoExcluiOMomentoDoA() {
        assertThat(enviar(b, mvc.put().uri("/api/v1/momentos/{id}", momentoDoA), """
                {"nome": "Alterado pelo B", "ordem": 5}
                """)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(enviar(b, mvc.patch().uri("/api/v1/momentos/{id}/status", momentoDoA), """
                {"ativo": false}
                """)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.delete().uri("/api/v1/momentos/{id}", momentoDoA).header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.NOT_FOUND);

        assertThat(jdbc.queryForObject("select nome || ' ' || ativo from momento_liturgico where id = ?",
                String.class, Long.valueOf(momentoDoA))).isEqualTo("Abertura true");
    }

    @Test
    void ministerioBNaoVinculaOMomentoDoA() {
        assertThat(Repertorio.cadastrarMusica(mvc, b, """
                {"titulo": "Alma Missionária", "momentoIds": [%s]}
                """.formatted(momentoDoA)))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail").isEqualTo("Momento " + momentoDoA + " não encontrado.");
    }

    @Test
    void ministerioBNaoFiltraPeloMomentoDoA() {
        assertThat(mvc.get().uri("/api/v1/musicas?momentoId=" + momentoDoA).header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.totalElementos").isEqualTo(0);
    }

    // Musica

    @Test
    void ministerioBNaoListaNemLeAMusicaDoA() {
        assertThat(mvc.get().uri("/api/v1/musicas?busca=ruah").header(TenantFilter.CABECALHO, b))
                .bodyJson().extractingPath("$.totalElementos").isEqualTo(0);
        assertThat(mvc.get().uri("/api/v1/musicas/{id}", musicaDoA).header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void ministerioBNaoAlteraNaoDesativaENaoExcluiAMusicaDoA() {
        assertThat(enviar(b, mvc.put().uri("/api/v1/musicas/{id}", musicaDoA), """
                {"titulo": "Alterada pelo B"}
                """)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(enviar(b, mvc.patch().uri("/api/v1/musicas/{id}/status", musicaDoA), """
                {"ativa": false}
                """)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.delete().uri("/api/v1/musicas/{id}", musicaDoA).header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.NOT_FOUND);

        assertThat(jdbc.queryForObject("select titulo || ' ' || ativa from musica where id = ?", String.class,
                Long.valueOf(musicaDoA))).isEqualTo("Ruah true");
        assertThat(jdbc.queryForObject("select count(*) from musica_momento where musica_id = ?", Integer.class,
                Long.valueOf(musicaDoA))).isEqualTo(1);
    }

    @Test
    void mesmaMusicaNoBFicaNoB() {
        String noB = Repertorio.criarMusica(mvc, b, "Ruah", "Amor e Adoração");

        assertThat(jdbc.queryForObject("select ministerio_id from musica where id = ?", Long.class,
                Long.valueOf(noB))).isEqualTo(Long.valueOf(b));
    }

    // TomVocalista

    @Test
    void ministerioBNaoVeNemRemoveOTomDoA() {
        assertThat(mvc.delete().uri("/api/v1/musicas/{id}/tons/{ministeriadoId}", musicaDoA, vocalistaDoA)
                .header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(Repertorio.definirTom(mvc, b, musicaDoA, vocalistaDoA, "E")).hasStatus(HttpStatus.NOT_FOUND);

        assertThat(jdbc.queryForObject("select tom from tom_vocalista where musica_id = ?", String.class,
                Long.valueOf(musicaDoA))).isEqualTo("D");
    }

    @Test
    void ministerioBNaoDaTomAoVocalistaDoANemOANaMusicaDoB() {
        assertThat(Repertorio.definirTom(mvc, b, musicaDoB, vocalistaDoA, "E"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.detail").isEqualTo("Ministeriado não encontrado.");
        assertThat(Repertorio.definirTom(mvc, a, musicaDoB, vocalistaDoA, "E"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.detail").isEqualTo("Música não encontrada.");
    }

    @Test
    void tomGravadoNoMinisterioDaMusica() {
        assertThat(Repertorio.definirTom(mvc, b, musicaDoB, vocalistaDoB, "G")).hasStatus(HttpStatus.OK);

        assertThat(jdbc.queryForObject("select ministerio_id from tom_vocalista where musica_id = ?", Long.class,
                Long.valueOf(musicaDoB))).isEqualTo(Long.valueOf(b));
    }

    @Test
    void bancoRecusaTomComVocalistaDeOutroMinisterio() {
        // A aplicação já impede (testes acima); aqui as FKs compostas barram até um insert direto.
        assertThatThrownBy(() -> jdbc.update("""
                insert into tom_vocalista (ministerio_id, musica_id, ministeriado_id, tom, criado_em, atualizado_em)
                values (?, ?, ?, 'E', now(), now())
                """, Long.valueOf(b), Long.valueOf(musicaDoB), Long.valueOf(vocalistaDoA)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private MvcTestResult enviar(String ministerio, MockMvcTester.MockMvcRequestBuilder requisicao, String corpo) {
        return requisicao.header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo)
                .exchange();
    }
}
