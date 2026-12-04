package com.mathdev.ministryhub.ministeriado.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.mathdev.ministryhub.shared.api.ProblemType;
import com.mathdev.ministryhub.shared.infra.RelogioConfig;
import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Funcoes;
import com.mathdev.ministryhub.support.Ministeriados;
import com.mathdev.ministryhub.support.Ministerios;

/** Casos 1 a 7 e 9 da spec: cadastro, reaproveitamento da pessoa, edição, status e exclusão. */
@AutoConfigureMockMvc
class MinisteriadoApiTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private String ministerio;
    private String cajon;
    private String flauta;

    @BeforeEach
    void criarMinisterioEFuncoes() {
        ministerio = Ministerios.criar(mvc, "Ministério de Música");
        cajon = Funcoes.criar(mvc, ministerio, "Cajón", "INSTRUMENTO");
        flauta = Funcoes.criar(mvc, ministerio, "Flauta", "INSTRUMENTO");
    }

    @Test
    void cadastroComPessoaNovaCriaPessoaEMinisteriado() {
        String email = Ministeriados.emailUnico("maria");

        MvcTestResult resultado = Ministeriados.cadastrar(mvc, ministerio, """
                {
                  "nome": " Maria Silva ",
                  "email": "%s",
                  "observacoes": "Disponível só aos domingos",
                  "funcoes": [
                    {"funcaoId": %s, "tipoMinisteriado": "SERVO"},
                    {"funcaoId": %s, "tipoMinisteriado": "PREPARACAO"}
                  ]
                }
                """.formatted(email.toUpperCase(), flauta, cajon));

        assertThat(resultado).hasStatus(HttpStatus.CREATED);
        String id = Ministeriados.campo(resultado, "$.id");
        assertThat(resultado.getResponse().getHeader("Location")).endsWith("/api/v1/ministeriados/" + id);
        assertThat(resultado).bodyJson().extractingPath("$.nome").isEqualTo("Maria Silva");
        assertThat(resultado).bodyJson().extractingPath("$.email").isEqualTo(email);
        assertThat(resultado).bodyJson().extractingPath("$.status").isEqualTo("ATIVO");
        assertThat(resultado).bodyJson().extractingPath("$.dataEntrada")
                .isEqualTo(LocalDate.now(RelogioConfig.FUSO).toString());
        assertThat(resultado).bodyJson().extractingPath("$.podeExcluir").isEqualTo(true);
        assertThat(resultado).bodyJson().extractingPath("$.funcoes[*].nome").asArray()
                .as("ordenadas por nome").containsExactly("Cajón", "Flauta");
        assertThat(resultado).bodyJson().extractingPath("$.funcoes[0].tipoMinisteriado").isEqualTo("PREPARACAO");
        assertThat(resultado).bodyJson().extractingPath("$.funcoes[0].funcaoAtiva").isEqualTo(true);

        assertThat(jdbc.queryForObject("select count(*) from pessoa where email = ?", Long.class, email))
                .isEqualTo(1L);
        assertThat(buscar(id)).hasStatus(HttpStatus.OK).bodyJson().extractingPath("$.nome").isEqualTo("Maria Silva");
    }

    @Test
    void mesmoEmailEmOutroMinisterioReaproveitaAPessoaSemRevelarOPrimeiro() {
        String outro = Ministerios.criar(mvc, "Outro Ministério");
        String voz = Funcoes.criar(mvc, outro, "Coral", "VOZ");
        String email = Ministeriados.emailUnico("joao");
        MvcTestResult primeiro = Ministeriados.cadastrar(mvc, ministerio,
                Ministeriados.corpo("João Pereira", email, "SERVO", cajon));

        MvcTestResult segundo = Ministeriados.cadastrar(mvc, outro,
                Ministeriados.corpo("Joao P.", "  " + email.toUpperCase() + " ", "SERVO", voz));

        assertThat(segundo).hasStatus(HttpStatus.CREATED);
        assertThat(Ministeriados.campo(segundo, "$.pessoaId")).isEqualTo(Ministeriados.campo(primeiro, "$.pessoaId"));
        assertThat(segundo).bodyJson().extractingPath("$.nome").as("vale o nome já salvo").isEqualTo("João Pereira");
        assertThat(corpo(segundo)).doesNotContain("ministerio").doesNotContain("Cajón");
        assertThat(jdbc.queryForObject("select count(*) from pessoa where email = ?", Long.class, email))
                .isEqualTo(1L);
    }

    @Test
    void pessoaQueJaEMinisteriadoDoMinisterioDa409() {
        String email = Ministeriados.emailUnico("ana");
        Ministeriados.criar(mvc, ministerio, "Ana", email, cajon);

        assertConflito(Ministeriados.cadastrar(mvc, ministerio, Ministeriados.corpo("Ana", email, "SERVO", flauta)),
                "Esta pessoa já é ministeriado deste ministério.");
    }

    @Test
    void funcaoDeOutroMinisterioEtratadaComoInexistente() {
        String outro = Ministerios.criar(mvc, "Outro Ministério");
        String funcaoDoOutro = Funcoes.criar(mvc, outro, "Cajón", "INSTRUMENTO");

        assertConflito(Ministeriados.cadastrar(mvc, ministerio,
                        Ministeriados.corpo("Ana", Ministeriados.emailUnico("ana"), "SERVO", funcaoDoOutro)),
                "Função " + funcaoDoOutro + " não encontrada.");
    }

    @Test
    void funcaoDesativadaNaoEntraEmCadastroNovo() {
        desativar(flauta);
        String email = Ministeriados.emailUnico("ana");

        assertConflito(Ministeriados.cadastrar(mvc, ministerio, Ministeriados.corpo("Ana", email, "SERVO", flauta)),
                "A função Flauta está desativada e não pode ser atribuída.");
        assertThat(jdbc.queryForObject("select count(*) from pessoa where email = ?", Long.class, email))
                .as("a pessoa criada no caminho é desfeita junto").isZero();
    }

    @Test
    void semFuncoesDa400() {
        assertThat(Ministeriados.cadastrar(mvc, ministerio,
                        Ministeriados.corpo("Ana", Ministeriados.emailUnico("ana"), "SERVO")))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.errors.funcoes").isEqualTo("Informe pelo menos uma função.");
    }

    @Test
    void funcaoRepetidaEEmailInvalidoDao400() {
        assertThat(Ministeriados.cadastrar(mvc, ministerio,
                        Ministeriados.corpo("Ana", "ana-sem-arroba", "SERVO", cajon, cajon)))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.type").isEqualTo(ProblemType.VALIDACAO.type().toString());
                    assertThat(json).extractingPath("$.errors.email").isEqualTo("E-mail inválido.");
                    assertThat(json).extractingPath("$.errors.funcoesSemRepeticao")
                            .isEqualTo("A mesma função foi informada mais de uma vez.");
                });
    }

    @Test
    void edicaoDeNomeDePessoaCompartilhadaDa409() {
        String outro = Ministerios.criar(mvc, "Outro Ministério");
        String voz = Funcoes.criar(mvc, outro, "Coral", "VOZ");
        String email = Ministeriados.emailUnico("rita");
        String id = Ministeriados.criar(mvc, ministerio, "Rita", email, cajon);
        Ministeriados.criar(mvc, outro, "Rita", email, voz);

        assertConflito(alterar(id, Ministeriados.corpo("Rita de Cássia", email, "SERVO", cajon)),
                "Os dados pessoais desta pessoa são compartilhados com outro ministério e não podem ser alterados aqui.");
        assertThat(alterar(id, Ministeriados.corpo("Rita", email, "PREPARACAO", cajon)))
                .as("sem mudar nome nem e-mail, a edição passa")
                .hasStatus(HttpStatus.OK);
    }

    @Test
    void edicaoDePessoaExclusivaTrocaDadosEFuncoes() {
        String email = Ministeriados.emailUnico("rita");
        String novoEmail = Ministeriados.emailUnico("rita.souza");
        String id = Ministeriados.criar(mvc, ministerio, "Rita", email, cajon, flauta);

        MvcTestResult resultado = alterar(id, """
                {
                  "nome": "Rita Souza",
                  "email": "%s",
                  "dataEntrada": "2025-01-05",
                  "funcoes": [{"funcaoId": %s, "tipoMinisteriado": "PREPARACAO"}]
                }
                """.formatted(novoEmail, cajon));

        assertThat(resultado).hasStatus(HttpStatus.OK);
        assertThat(resultado).bodyJson().extractingPath("$.nome").isEqualTo("Rita Souza");
        assertThat(resultado).bodyJson().extractingPath("$.email").isEqualTo(novoEmail);
        assertThat(resultado).bodyJson().extractingPath("$.dataEntrada").isEqualTo("2025-01-05");
        assertThat(resultado).bodyJson().extractingPath("$.funcoes[*].nome").asArray().containsExactly("Cajón");
        assertThat(resultado).bodyJson().extractingPath("$.funcoes[0].tipoMinisteriado").isEqualTo("PREPARACAO");
        assertThat(jdbc.queryForObject("select count(*) from ministeriado_funcao where ministeriado_id = ?",
                Long.class, Long.valueOf(id))).isEqualTo(1L);
    }

    @Test
    void edicaoParaEmailDeOutraPessoaDa409() {
        String emailDoJoao = Ministeriados.emailUnico("joao");
        Ministeriados.criar(mvc, ministerio, "João", emailDoJoao, cajon);
        String id = Ministeriados.criar(mvc, ministerio, "Rita", Ministeriados.emailUnico("rita"), cajon);

        assertConflito(alterar(id, Ministeriados.corpo("Rita", emailDoJoao, "SERVO", cajon)),
                "Este e-mail já pertence a outra pessoa.");
    }

    @Test
    void edicaoMantemFuncaoDesativadaQueJaTinhaMasNaoAceitaNova() {
        String id = Ministeriados.criar(mvc, ministerio, "Rita", Ministeriados.emailUnico("rita"), cajon);
        String email = jdbc.queryForObject(
                "select p.email from pessoa p join ministeriado m on m.pessoa_id = p.id where m.id = ?",
                String.class, Long.valueOf(id));
        desativar(cajon);
        desativar(flauta);

        assertThat(alterar(id, Ministeriados.corpo("Rita", email, "PREPARACAO", cajon)))
                .hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.funcoes[0].funcaoAtiva").isEqualTo(false);
        assertConflito(alterar(id, Ministeriados.corpo("Rita", email, "SERVO", cajon, flauta)),
                "A função Flauta está desativada e não pode ser atribuída.");
    }

    @Test
    void inativarEReativarMantemAsFuncoes() {
        String id = Ministeriados.criar(mvc, ministerio, "Rita", Ministeriados.emailUnico("rita"), cajon);

        assertThat(alterarStatus(id, "INATIVO")).hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.status").isEqualTo("INATIVO");
        assertThat(alterarStatus(id, "ATIVO")).hasStatus(HttpStatus.OK)
                .bodyJson().extractingPath("$.funcoes[*].nome").asArray().containsExactly("Cajón");
    }

    @Test
    void exclusaoApagaAPessoaSemOutroVinculo() {
        String email = Ministeriados.emailUnico("rita");
        String id = Ministeriados.criar(mvc, ministerio, "Rita", email, cajon);

        assertThat(excluir(id)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(buscar(id)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(jdbc.queryForObject("select count(*) from pessoa where email = ?", Long.class, email)).isZero();
    }

    @Test
    void exclusaoMantemAPessoaComOutroVinculo() {
        String outro = Ministerios.criar(mvc, "Outro Ministério");
        String voz = Funcoes.criar(mvc, outro, "Coral", "VOZ");
        String email = Ministeriados.emailUnico("rita");
        String id = Ministeriados.criar(mvc, ministerio, "Rita", email, cajon);
        String noOutro = Ministeriados.criar(mvc, outro, "Rita", email, voz);

        assertThat(excluir(id)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(jdbc.queryForObject("select count(*) from pessoa where email = ?", Long.class, email)).isEqualTo(1L);
        assertThat(mvc.get().uri("/api/v1/ministeriados/{id}", noOutro).header(TenantFilter.CABECALHO, outro))
                .hasStatus(HttpStatus.OK);
    }

    @Test
    void excluirFuncaoUsadaPorMinisteriadoDa409() {
        String id = Ministeriados.criar(mvc, ministerio, "Rita", Ministeriados.emailUnico("rita"), cajon);

        assertConflito(mvc.delete().uri("/api/v1/funcoes/{id}", cajon).header(TenantFilter.CABECALHO, ministerio)
                .exchange(), "Função em uso. Desative-a em vez de excluir.");

        assertThat(excluir(id)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.delete().uri("/api/v1/funcoes/{id}", cajon).header(TenantFilter.CABECALHO, ministerio))
                .as("sem uso, a função pode ser excluída").hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void ministerioInativoNaoAceitaCadastro() {
        Ministerios.inativar(mvc, ministerio);

        assertThat(Ministeriados.cadastrar(mvc, ministerio,
                        Ministeriados.corpo("Ana", Ministeriados.emailUnico("ana"), "SERVO", cajon)))
                .hasStatus(HttpStatus.CONFLICT);
    }

    private MvcTestResult buscar(String id) {
        return mvc.get().uri("/api/v1/ministeriados/{id}", id).header(TenantFilter.CABECALHO, ministerio).exchange();
    }

    private MvcTestResult alterar(String id, String corpo) {
        return mvc.put().uri("/api/v1/ministeriados/{id}", id)
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo)
                .exchange();
    }

    private MvcTestResult alterarStatus(String id, String status) {
        return mvc.patch().uri("/api/v1/ministeriados/{id}/status", id)
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"" + status + "\"}")
                .exchange();
    }

    private MvcTestResult excluir(String id) {
        return mvc.delete().uri("/api/v1/ministeriados/{id}", id).header(TenantFilter.CABECALHO, ministerio).exchange();
    }

    private void desativar(String funcao) {
        assertThat(mvc.patch().uri("/api/v1/funcoes/{id}/status", funcao)
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ativa\": false}"))
                .hasStatus(HttpStatus.OK);
    }

    private static String corpo(MvcTestResult resultado) {
        return new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private static void assertConflito(MvcTestResult resultado, String detail) {
        assertThat(resultado).hasStatus(HttpStatus.CONFLICT);
        assertThat(resultado).bodyJson().extractingPath("$.type").isEqualTo(ProblemType.CONFLITO.type().toString());
        assertThat(resultado).bodyJson().extractingPath("$.detail").isEqualTo(detail);
    }
}
