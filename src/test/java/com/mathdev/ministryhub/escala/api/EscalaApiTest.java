package com.mathdev.ministryhub.escala.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import com.mathdev.ministryhub.shared.api.ProblemType;
import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Escalas;
import com.mathdev.ministryhub.support.Ministeriados;
import com.mathdev.ministryhub.support.Ministerios;
import com.mathdev.ministryhub.support.Repertorio;

/**
 * Casos 1, 2, 3, 7, 8 e 10 da spec, de ponta a ponta: API, serviço, agregado e banco. Cada teste
 * cria o próprio ministério, com Maria (voz e violão) e João (violão), e uma escala futura.
 */
@AutoConfigureMockMvc
class EscalaApiTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private String ministerio;
    private String voz;
    private String violao;
    private String maria;
    private String joao;
    private String escala;

    @BeforeEach
    void montarMinisterio() {
        ministerio = Ministerios.criar(mvc, "Ministério de Música");
        voz = Repertorio.idPorNome(mvc, ministerio, "funcoes", "Voz");
        violao = Repertorio.idPorNome(mvc, ministerio, "funcoes", "Violão");
        maria = Ministeriados.criar(mvc, ministerio, "Maria Silva", Ministeriados.emailUnico("maria"), voz, violao);
        joao = Ministeriados.criar(mvc, ministerio, "João Souza", Ministeriados.emailUnico("joao"), violao);
        escala = Escalas.criar(mvc, ministerio, "Missa de domingo 19h", 10);
    }

    // Caso 1: fluxo completo

    @Test
    void fluxoCompletoDeCriarAteConfirmar() {
        MvcTestResult criada = Escalas.cadastrar(mvc, ministerio, """
                {"titulo": "  Missa de Natal ", "inicio": "%s", "fim": "%s", "local": "Matriz"}
                """.formatted(Escalas.daquiA(20, 19), Escalas.daquiA(20, 21)));
        assertThat(criada).hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "http://localhost/api/v1/escalas/" + Ministeriados.campo(criada, "$.id"));
        assertThat(criada).bodyJson().extractingPath("$.titulo").isEqualTo("Missa de Natal");
        assertThat(criada).bodyJson().extractingPath("$.status").isEqualTo("RASCUNHO");
        assertThat(criada).bodyJson().extractingPath("$.inicio").asString().endsWith("-03:00");
        String natal = Ministeriados.campo(criada, "$.id");

        String integranteMaria = Escalas.adicionarIntegrante(mvc, ministerio, natal, maria, voz);
        String integranteJoao = Escalas.adicionarIntegrante(mvc, ministerio, natal, joao, violao);
        String ruah = Repertorio.criarMusica(mvc, ministerio, "Ruah", "Amor e Adoração");
        String comunhao = Repertorio.idPorNome(mvc, ministerio, "momentos", "Comunhão");
        MvcTestResult musicas = Escalas.definirMusicas(mvc, ministerio, natal, """
                [{"musicaId": %s, "momentoId": %s, "tom": "d", "vocalistaId": %s}]
                """.formatted(ruah, comunhao, maria));
        assertThat(musicas).hasStatus(HttpStatus.OK);
        assertThat(musicas).bodyJson().extractingPath("$.musicas[0].ordem").isEqualTo(1);
        assertThat(musicas).bodyJson().extractingPath("$.musicas[0].titulo").isEqualTo("Ruah");
        assertThat(musicas).bodyJson().extractingPath("$.musicas[0].momento").isEqualTo("Comunhão");
        assertThat(musicas).bodyJson().extractingPath("$.musicas[0].tom").isEqualTo("D");
        assertThat(musicas).bodyJson().extractingPath("$.musicas[0].vocalista").isEqualTo("Maria Silva");

        assertThat(Escalas.publicar(mvc, ministerio, natal))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.status").isEqualTo("PUBLICADA");

        assertThat(confirmar(natal, integranteMaria, """
                {"status": "CONFIRMADO"}
                """)).hasStatus(HttpStatus.OK);
        MvcTestResult recusa = confirmar(natal, integranteJoao, """
                {"status": "RECUSADO", "motivo": "Viagem"}
                """);
        assertThat(recusa).hasStatus(HttpStatus.OK);
        assertThat(recusa).bodyJson().extractingPath("$.integrantes[?(@.nome == 'Maria Silva')].confirmacao")
                .asArray().containsExactly("CONFIRMADO");
        assertThat(recusa).bodyJson().extractingPath("$.integrantes[?(@.nome == 'João Souza')].confirmacaoOrigem")
                .asArray().containsExactly("COORDENADOR");
        assertThat(recusa).bodyJson().extractingPath("$.avisos[0].tipo").isEqualTo("INTEGRANTE_RECUSOU");
        assertThat(recusa).bodyJson().extractingPath("$.avisos[0].mensagem")
                .isEqualTo("João Souza recusou a escala: Viagem.");

        assertThat(jdbc.queryForObject(
                "select ministerio_id from escala_integrante where id = ?", Long.class, Long.valueOf(integranteMaria)))
                .isEqualTo(Long.valueOf(ministerio));
    }

    @Test
    void corpoInvalidoDa400ComOsCampos() {
        MvcTestResult resultado = Escalas.cadastrar(mvc, ministerio, """
                {"inicio": "%s", "fim": "%s"}
                """.formatted(Escalas.daquiA(5, 21), Escalas.daquiA(5, 19)));

        assertThat(resultado).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.type").isEqualTo(ProblemType.VALIDACAO.type().toString());
        assertThat(resultado).bodyJson().extractingPath("$.errors.titulo").isEqualTo("Título é obrigatório.");
        assertThat(resultado).bodyJson().extractingPath("$.errors.fimDepoisDoInicio")
                .isEqualTo("O fim deve ser depois do início.");
        assertThat(Escalas.cadastrar(mvc, ministerio, """
                {"titulo": "Retiro", "inicio": "%s", "fim": "%s"}
                """.formatted(Escalas.daquiA(5, 8), Escalas.daquiA(6, 9))))
                .bodyJson().extractingPath("$.errors.duracaoAte24Horas")
                .isEqualTo("A escala deve durar no máximo 24 horas.");
    }

    @Test
    void tomInvalidoEFuncaoRepetidaDao400() {
        String ruah = Repertorio.criarMusica(mvc, ministerio, "Ruah", "Amor e Adoração");
        assertThat(Escalas.definirMusicas(mvc, ministerio, escala, """
                [{"musicaId": %s, "tom": "H"}]
                """.formatted(ruah))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(Escalas.adicionar(mvc, ministerio, escala, maria, voz, voz))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.errors.funcoesSemRepeticao")
                .isEqualTo("A mesma função foi informada mais de uma vez.");
    }

    // Caso 2

    @Test
    void funcaoQueNaoEDoMinisteriadoDa409() {
        assertConflito(Escalas.adicionar(mvc, ministerio, escala, joao, voz), "A função Voz não é deste ministeriado.");
    }

    @Test
    void ministeriadoInativoDa409() {
        assertThat(mvc.patch().uri("/api/v1/ministeriados/{id}/status", joao)
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"status": "INATIVO"}
                        """)).hasStatus(HttpStatus.OK);

        assertConflito(Escalas.adicionar(mvc, ministerio, escala, joao, violao),
                "Ministeriado inativo não pode ser escalado.");
    }

    @Test
    void ministeriadoInativadoDepoisContinuaNaEscalaComAviso() {
        Escalas.adicionarIntegrante(mvc, ministerio, escala, joao, violao);
        assertThat(mvc.patch().uri("/api/v1/ministeriados/{id}/status", joao)
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"status": "INATIVO"}
                        """)).hasStatus(HttpStatus.OK);

        MvcTestResult resultado = Escalas.buscar(mvc, ministerio, escala);
        assertThat(resultado).bodyJson().extractingPath("$.integrantes[0].ativo").isEqualTo(false);
        assertThat(resultado).bodyJson().extractingPath("$.avisos[0].tipo").isEqualTo("MINISTERIADO_INATIVO");
    }

    @Test
    void ministeriadoDuasVezesNaEscalaDa409() {
        Escalas.adicionarIntegrante(mvc, ministerio, escala, maria, voz);

        assertConflito(Escalas.adicionar(mvc, ministerio, escala, maria, violao), "Este ministeriado já está na escala.");
    }

    @Test
    void trocarAsFuncoesDoIntegrante() {
        String integrante = Escalas.adicionarIntegrante(mvc, ministerio, escala, maria, voz);

        assertThat(mvc.put().uri("/api/v1/escalas/{id}/integrantes/{integranteId}", escala, integrante)
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"funcaoIds\": [%s, %s]}".formatted(voz, violao)))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.integrantes[0].funcoes[*].nome").asArray()
                .containsExactly("Violão", "Voz");
    }

    // Caso 3

    @Test
    void vocalistaSemFuncaoDeVozNaEscalaDa409() {
        Escalas.adicionarIntegrante(mvc, ministerio, escala, maria, violao);
        String ruah = Repertorio.criarMusica(mvc, ministerio, "Ruah", "Amor e Adoração");

        assertConflito(Escalas.definirMusicas(mvc, ministerio, escala, """
                [{"musicaId": %s, "vocalistaId": %s}]
                """.formatted(ruah, maria)), "O vocalista precisa ser integrante da escala com função de voz.");
    }

    @Test
    void tomPadraoVemDoTomDoVocalistaSenaoDoOriginal() {
        Escalas.adicionarIntegrante(mvc, ministerio, escala, maria, voz);
        String ruah = Ministeriados.campo(Repertorio.cadastrarMusica(mvc, ministerio, """
                {"titulo": "Ruah", "tomOriginal": "C"}
                """), "$.id");
        assertThat(Repertorio.definirTom(mvc, ministerio, ruah, maria, "D")).hasStatus(HttpStatus.OK);

        MvcTestResult resultado = Escalas.definirMusicas(mvc, ministerio, escala, """
                [{"musicaId": %s, "vocalistaId": %s}, {"musicaId": %s}]
                """.formatted(ruah, maria, ruah));

        assertThat(resultado).hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.musicas[*].tom").asArray().containsExactly("D", "C");
        assertThat(resultado).bodyJson().extractingPath("$.musicas[*].ordem").asArray().containsExactly(1, 2);
    }

    @Test
    void substituirAsMusicasRenumeraEApagaAsQueSaem() {
        String ruah = Repertorio.criarMusica(mvc, ministerio, "Ruah", "Amor e Adoração");
        String santo = Repertorio.criarMusica(mvc, ministerio, "Santo", "Shalom");
        String final_ = Repertorio.criarMusica(mvc, ministerio, "Final", "Shalom");
        assertThat(Escalas.definirMusicas(mvc, ministerio, escala, """
                [{"musicaId": %s}, {"musicaId": %s}, {"musicaId": %s}]
                """.formatted(ruah, santo, final_))).hasStatus(HttpStatus.OK);

        assertThat(Escalas.definirMusicas(mvc, ministerio, escala, """
                [{"musicaId": %s}, {"musicaId": %s}]
                """.formatted(final_, ruah)))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.musicas[*].titulo").asArray().containsExactly("Final", "Ruah");
        assertThat(jdbc.queryForObject("select count(*) from escala_musica where escala_id = ?", Integer.class,
                Long.valueOf(escala))).isEqualTo(2);
    }

    @Test
    void musicaDesativadaNaoEntraNaEscala() {
        String ruah = Repertorio.criarMusica(mvc, ministerio, "Ruah", "Amor e Adoração");
        assertThat(mvc.patch().uri("/api/v1/musicas/{id}/status", ruah)
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"ativa": false}
                        """)).hasStatus(HttpStatus.OK);

        assertConflito(Escalas.definirMusicas(mvc, ministerio, escala, "[{\"musicaId\": %s}]".formatted(ruah)),
                "A música Ruah está desativada e não pode entrar na escala.");
    }

    @Test
    void vocalistaNaoSaiDaEscalaEnquantoCanta() {
        String integrante = Escalas.adicionarIntegrante(mvc, ministerio, escala, maria, voz);
        String ruah = Repertorio.criarMusica(mvc, ministerio, "Ruah", "Amor e Adoração");
        assertThat(Escalas.definirMusicas(mvc, ministerio, escala, """
                [{"musicaId": %s, "vocalistaId": %s}]
                """.formatted(ruah, maria))).hasStatus(HttpStatus.OK);

        assertConflito(removerIntegrante(integrante),
                "Este integrante é vocalista de uma música da escala. Troque o vocalista antes.");
        assertThat(Escalas.definirMusicas(mvc, ministerio, escala, "[]")).hasStatus(HttpStatus.OK);
        assertThat(removerIntegrante(integrante)).hasStatus(HttpStatus.NO_CONTENT);
    }

    // Caso 7

    @Test
    void publicarSemIntegranteDa409() {
        assertConflito(Escalas.publicar(mvc, ministerio, escala),
                "A escala precisa de pelo menos um integrante para ser publicada.");
    }

    @Test
    void excluirEscalaPublicadaDa409ECancelarDa200() {
        Escalas.adicionarIntegrante(mvc, ministerio, escala, maria, voz);
        assertThat(Escalas.publicar(mvc, ministerio, escala)).hasStatus(HttpStatus.OK);

        assertConflito(excluir(escala), "Só escala em rascunho pode ser excluída. Cancele-a.");
        assertThat(mvc.post().uri("/api/v1/escalas/{id}/cancelar", escala).header(TenantFilter.CABECALHO, ministerio))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.status").isEqualTo("CANCELADA");
        assertConflito(Escalas.adicionar(mvc, ministerio, escala, joao, violao), "Escala cancelada não pode ser alterada.");
    }

    @Test
    void excluirRascunhoApagaIntegrantesEMusicas() {
        String integrante = Escalas.adicionarIntegrante(mvc, ministerio, escala, maria, voz);
        String ruah = Repertorio.criarMusica(mvc, ministerio, "Ruah", "Amor e Adoração");
        assertThat(Escalas.definirMusicas(mvc, ministerio, escala, "[{\"musicaId\": %s}]".formatted(ruah)))
                .hasStatus(HttpStatus.OK);

        assertThat(excluir(escala)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(Escalas.buscar(mvc, ministerio, escala)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(jdbc.queryForObject("select count(*) from escala_integrante_funcao where escala_integrante_id = ?",
                Integer.class, Long.valueOf(integrante))).isZero();
    }

    // Caso 8

    @Test
    void escalaRealizadaNaoMudaIntegrantesMasAceitaConfirmacaoEObservacoes() throws Exception {
        String integrante = Escalas.adicionarIntegrante(mvc, ministerio, escala, maria, voz);
        passarParaOPassado(escala);

        assertConflito(Escalas.adicionar(mvc, ministerio, escala, joao, violao), "Escala já realizada não pode ser alterada.");
        assertConflito(removerIntegrante(integrante), "Escala já realizada não pode ser alterada.");
        assertThat(confirmar(escala, integrante, """
                {"status": "CONFIRMADO"}
                """)).hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.realizada").isEqualTo(true);

        MvcTestResult atual = Escalas.buscar(mvc, ministerio, escala);
        String corpo = atual.getResponse().getContentAsString(StandardCharsets.UTF_8);
        String inicio = JsonPath.read(corpo, "$.inicio");
        String fim = JsonPath.read(corpo, "$.fim");
        assertThat(alterar(escala, """
                {"titulo": "Missa de domingo 19h", "inicio": "%s", "fim": "%s", "observacoes": "Foi ótima"}
                """.formatted(inicio, fim))).hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.observacoes").isEqualTo("Foi ótima");
        assertConflito(alterar(escala, """
                {"titulo": "Outro título", "inicio": "%s", "fim": "%s"}
                """.formatted(inicio, fim)), "Escala já realizada não pode ser alterada.");
    }

    // Caso 10

    @Test
    void historicoDeExecucoesTemSoEscalasPublicadasJaRealizadas() {
        String ruah = Repertorio.criarMusica(mvc, ministerio, "Ruah", "Amor e Adoração");
        Escalas.adicionarIntegrante(mvc, ministerio, escala, maria, voz);
        assertThat(Escalas.definirMusicas(mvc, ministerio, escala, """
                [{"musicaId": %s, "tom": "D", "vocalistaId": %s}]
                """.formatted(ruah, maria))).hasStatus(HttpStatus.OK);
        assertThat(Escalas.publicar(mvc, ministerio, escala)).hasStatus(HttpStatus.OK);
        String futura = Escalas.criar(mvc, ministerio, "Missa futura", 30);
        assertThat(Escalas.definirMusicas(mvc, ministerio, futura, "[{\"musicaId\": %s}]".formatted(ruah)))
                .hasStatus(HttpStatus.OK);
        passarParaOPassado(escala);

        MvcTestResult resultado = mvc.get().uri("/api/v1/musicas/{id}/execucoes", ruah)
                .header(TenantFilter.CABECALHO, ministerio).exchange();

        assertThat(resultado).hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.totalElementos").isEqualTo(1);
        assertThat(resultado).bodyJson().extractingPath("$.conteudo[0].escalaId").isEqualTo(Integer.valueOf(escala));
        assertThat(resultado).bodyJson().extractingPath("$.conteudo[0].tom").isEqualTo("D");
        assertThat(resultado).bodyJson().extractingPath("$.conteudo[0].vocalista").isEqualTo("Maria Silva");
        assertThat(mvc.get().uri("/api/v1/musicas/{id}/execucoes", 999_999)
                .header(TenantFilter.CABECALHO, ministerio)).hasStatus(HttpStatus.NOT_FOUND);
    }

    // Listagem

    @Test
    void listagemPadraoMostraDeHojeEmDianteFiltraEOrdenaPorInicio() {
        String antes = Escalas.criar(mvc, ministerio, "Ensaio", 3);
        String passada = Escalas.criar(mvc, ministerio, "Antiga", 2);
        passarParaOPassado(passada);
        Escalas.adicionarIntegrante(mvc, ministerio, escala, maria, voz);

        assertThat(listar("")).bodyJson().extractingPath("$.conteudo[*].id").asArray()
                .containsExactly(Integer.valueOf(antes), Integer.valueOf(escala));
        assertThat(listar("ministeriadoId=" + maria)).bodyJson().extractingPath("$.conteudo[*].id").asArray()
                .containsExactly(Integer.valueOf(escala));
        assertThat(listar("status=PUBLICADA")).bodyJson().extractingPath("$.totalElementos").isEqualTo(0);
        assertThat(listar("de=2000-01-01&ate=" + Escalas.daquiA(5, 0).substring(0, 10)))
                .bodyJson().extractingPath("$.conteudo[*].titulo").asArray().containsExactly("Antiga", "Ensaio");
        assertThat(listar("de=ontem")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private MvcTestResult listar(String filtros) {
        return mvc.get().uri("/api/v1/escalas?" + filtros).header(TenantFilter.CABECALHO, ministerio).exchange();
    }

    private MvcTestResult confirmar(String escalaId, String integrante, String corpo) {
        return mvc.patch().uri("/api/v1/escalas/{id}/integrantes/{integranteId}/confirmacao", escalaId, integrante)
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo)
                .exchange();
    }

    private MvcTestResult alterar(String escalaId, String corpo) {
        return mvc.put().uri("/api/v1/escalas/{id}", escalaId)
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo)
                .exchange();
    }

    private MvcTestResult removerIntegrante(String integrante) {
        return mvc.delete().uri("/api/v1/escalas/{id}/integrantes/{integranteId}", escala, integrante)
                .header(TenantFilter.CABECALHO, ministerio)
                .exchange();
    }

    private MvcTestResult excluir(String escalaId) {
        return mvc.delete().uri("/api/v1/escalas/{id}", escalaId).header(TenantFilter.CABECALHO, ministerio).exchange();
    }

    /** Leva a escala 60 dias para trás direto no banco: pela API, uma escala passada não muda. */
    private void passarParaOPassado(String escalaId) {
        jdbc.update("update escala set inicio = inicio - interval '60 days', fim = fim - interval '60 days' where id = ?",
                Long.valueOf(escalaId));
    }

    private static void assertConflito(MvcTestResult resultado, String detalhe) {
        assertThat(resultado).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail").isEqualTo(detalhe);
    }
}
