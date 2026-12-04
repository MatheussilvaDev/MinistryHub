package com.mathdev.ministryhub.escala.api;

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
import com.mathdev.ministryhub.support.Escalas;
import com.mathdev.ministryhub.support.Ministeriados;
import com.mathdev.ministryhub.support.Ministerios;
import com.mathdev.ministryhub.support.Repertorio;

/**
 * Caso 11 da spec, o teste de isolamento obrigatório de {@code Escala}, {@code EscalaIntegrante}
 * e {@code EscalaMusica}: o ministério B não lista, não lê, não altera, não publica, não cancela,
 * não exclui e não confirma nada na escala do A, e não usa na própria escala o ministeriado, a
 * função, a música nem o momento do A. Cada tentativa recebe 404 (ou 409, quando o id vem no
 * corpo), e o banco confere que nada mudou.
 */
@AutoConfigureMockMvc
class EscalaIsolamentoTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private String a;
    private String b;
    private String vozDoA;
    private String mariaDoA;
    private String musicaDoA;
    private String momentoDoA;
    private String escalaDoA;
    private String integranteDoA;
    private String vozDoB;
    private String pauloDoB;
    private String escalaDoB;

    @BeforeEach
    void montar() {
        a = Ministerios.criar(mvc, "Ministério A");
        b = Ministerios.criar(mvc, "Ministério B");
        vozDoA = Repertorio.idPorNome(mvc, a, "funcoes", "Voz");
        mariaDoA = Ministeriados.criar(mvc, a, "Maria", Ministeriados.emailUnico("maria"), vozDoA);
        musicaDoA = Repertorio.criarMusica(mvc, a, "Ruah", "Amor e Adoração");
        momentoDoA = Repertorio.idPorNome(mvc, a, "momentos", "Entrada");
        escalaDoA = Escalas.criar(mvc, a, "Escala do A", 10);
        integranteDoA = Escalas.adicionarIntegrante(mvc, a, escalaDoA, mariaDoA, vozDoA);
        assertThat(Escalas.definirMusicas(mvc, a, escalaDoA, """
                [{"musicaId": %s, "momentoId": %s, "vocalistaId": %s}]
                """.formatted(musicaDoA, momentoDoA, mariaDoA))).hasStatus(HttpStatus.OK);

        vozDoB = Repertorio.idPorNome(mvc, b, "funcoes", "Voz");
        pauloDoB = Ministeriados.criar(mvc, b, "Paulo", Ministeriados.emailUnico("paulo"), vozDoB);
        escalaDoB = Escalas.criar(mvc, b, "Escala do B", 10);
    }

    @Test
    void ministerioBNaoListaNemLeAEscalaDoA() {
        assertThat(mvc.get().uri("/api/v1/escalas").header(TenantFilter.CABECALHO, b))
                .bodyJson().extractingPath("$.conteudo[*].titulo").asArray().containsExactly("Escala do B");
        assertThat(mvc.get().uri("/api/v1/escalas?ministeriadoId=" + mariaDoA).header(TenantFilter.CABECALHO, b))
                .bodyJson().extractingPath("$.totalElementos").isEqualTo(0);
        assertThat(Escalas.buscar(mvc, b, escalaDoA)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/v1/musicas/{id}/execucoes", musicaDoA).header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void ministerioBNaoAlteraNaoPublicaNaoCancelaENaoExcluiAEscalaDoA() {
        assertThat(enviar(b, mvc.put().uri("/api/v1/escalas/{id}", escalaDoA), """
                {"titulo": "Alterada pelo B", "inicio": "%s", "fim": "%s"}
                """.formatted(Escalas.daquiA(10, 19), Escalas.daquiA(10, 21)))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(Escalas.publicar(mvc, b, escalaDoA)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.post().uri("/api/v1/escalas/{id}/cancelar", escalaDoA).header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.delete().uri("/api/v1/escalas/{id}", escalaDoA).header(TenantFilter.CABECALHO, b))
                .hasStatus(HttpStatus.NOT_FOUND);

        assertThat(jdbc.queryForObject("select titulo || ' ' || status from escala where id = ?", String.class,
                Long.valueOf(escalaDoA))).isEqualTo("Escala do A RASCUNHO");
    }

    @Test
    void ministerioBNaoMexeNosIntegrantesNemNasMusicasDoA() {
        assertThat(enviar(b, mvc.patch().uri("/api/v1/escalas/{id}/integrantes/{integranteId}/confirmacao",
                escalaDoA, integranteDoA), """
                {"status": "RECUSADO"}
                """)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(enviar(b, mvc.put().uri("/api/v1/escalas/{id}/integrantes/{integranteId}", escalaDoA, integranteDoA),
                "{\"funcaoIds\": [%s]}".formatted(vozDoB))).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.delete().uri("/api/v1/escalas/{id}/integrantes/{integranteId}", escalaDoA, integranteDoA)
                .header(TenantFilter.CABECALHO, b)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(Escalas.adicionar(mvc, b, escalaDoA, pauloDoB, vozDoB)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(Escalas.definirMusicas(mvc, b, escalaDoA, "[]")).hasStatus(HttpStatus.NOT_FOUND);

        assertThat(jdbc.queryForObject("select confirmacao from escala_integrante where id = ?", String.class,
                Long.valueOf(integranteDoA))).isEqualTo("PENDENTE");
        assertThat(jdbc.queryForObject("select count(*) from escala_musica where escala_id = ?", Integer.class,
                Long.valueOf(escalaDoA))).isEqualTo(1);
    }

    @Test
    void integranteDoANaoEEncontradoPelaEscalaDoB() {
        assertThat(enviar(b, mvc.patch().uri("/api/v1/escalas/{id}/integrantes/{integranteId}/confirmacao",
                escalaDoB, integranteDoA), """
                {"status": "RECUSADO"}
                """)).hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.detail").isEqualTo("Integrante não encontrado nesta escala.");
    }

    @Test
    void ministerioBNaoEscalaOMinisteriadoNemAFuncaoDoA() {
        assertConflito(Escalas.adicionar(mvc, b, escalaDoB, mariaDoA, vozDoB), "Ministeriado " + mariaDoA + " não encontrado.");
        assertConflito(Escalas.adicionar(mvc, b, escalaDoB, pauloDoB, vozDoA), "Função " + vozDoA + " não encontrada.");
    }

    @Test
    void ministerioBNaoUsaAMusicaNemOMomentoDoA() {
        assertConflito(Escalas.definirMusicas(mvc, b, escalaDoB, "[{\"musicaId\": %s}]".formatted(musicaDoA)),
                "Música " + musicaDoA + " não encontrada.");
        String musicaDoB = Repertorio.criarMusica(mvc, b, "Santo", "Shalom");
        assertConflito(Escalas.definirMusicas(mvc, b, escalaDoB, """
                [{"musicaId": %s, "momentoId": %s}]
                """.formatted(musicaDoB, momentoDoA)), "Momento " + momentoDoA + " não encontrado.");
        assertConflito(Escalas.definirMusicas(mvc, b, escalaDoB, """
                [{"musicaId": %s, "vocalistaId": %s}]
                """.formatted(musicaDoB, mariaDoA)), "O vocalista precisa ser integrante da escala com função de voz.");
    }

    @Test
    void escalaGravadaNoMinisterioDaRequisicao() {
        assertThat(jdbc.queryForObject("select ministerio_id from escala where id = ?", Long.class,
                Long.valueOf(escalaDoB))).isEqualTo(Long.valueOf(b));
        assertThat(jdbc.queryForObject("select ministerio_id from escala_musica where escala_id = ?", Long.class,
                Long.valueOf(escalaDoA))).isEqualTo(Long.valueOf(a));
    }

    @Test
    void bancoRecusaIntegranteOuMusicaDeOutroMinisterio() {
        // A aplicação já impede (testes acima); aqui as FKs compostas barram até um insert direto.
        assertThatThrownBy(() -> jdbc.update("""
                insert into escala_integrante (ministerio_id, escala_id, ministeriado_id, confirmacao, criado_em, atualizado_em)
                values (?, ?, ?, 'PENDENTE', now(), now())
                """, Long.valueOf(b), Long.valueOf(escalaDoB), Long.valueOf(mariaDoA)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("""
                insert into escala_musica (ministerio_id, escala_id, musica_id, ordem, criado_em, atualizado_em)
                values (?, ?, ?, 1, now(), now())
                """, Long.valueOf(b), Long.valueOf(escalaDoB), Long.valueOf(musicaDoA)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private MvcTestResult enviar(String ministerio, MockMvcTester.MockMvcRequestBuilder requisicao, String corpo) {
        return requisicao.header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo)
                .exchange();
    }

    private static void assertConflito(MvcTestResult resultado, String detalhe) {
        assertThat(resultado).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail").isEqualTo(detalhe);
    }
}
