package com.mathdev.ministryhub.ministeriado.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Funcoes;
import com.mathdev.ministryhub.support.Ministeriados;
import com.mathdev.ministryhub.support.Ministerios;

/**
 * Caso 12 da spec: dois cadastros simultâneos do mesmo e-mail novo, em ministérios diferentes,
 * terminam com uma {@code Pessoa} só e os dois cadastros aceitos (ver
 * {@code PessoaRepository.inserirSeNaoExistir}).
 */
@AutoConfigureMockMvc
class PessoaCadastroSimultaneoTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DataSource dataSource;

    /**
     * A corrida forçada, passo a passo: outra transação grava a pessoa e ainda não confirma; o
     * cadastro pela API fica esperando por ela no {@code insert ... on conflict}; a outra
     * confirma; o cadastro segue e é ligado à pessoa que ela gravou.
     */
    @Test
    void cadastroQueEncontraOMesmoEmailSendoGravadoEsperaEReaproveitaAPessoa() throws Exception {
        String ministerio = Ministerios.criar(mvc, "Ministério A");
        String cajon = Funcoes.criar(mvc, ministerio, "Cajón", "INSTRUMENTO");
        String email = Ministeriados.emailUnico("rita");

        try (Connection outraTransacao = dataSource.getConnection()) {
            outraTransacao.setAutoCommit(false);
            try (PreparedStatement insert = outraTransacao.prepareStatement(
                    "insert into pessoa (nome, email, criado_em, atualizado_em) values ('Rita Primeira', ?, now(), now())")) {
                insert.setString(1, email);
                insert.executeUpdate();
            }

            CompletableFuture<MvcTestResult> cadastro = CompletableFuture.supplyAsync(() ->
                    Ministeriados.cadastrar(mvc, ministerio, Ministeriados.corpo("Rita Segunda", email, "SERVO", cajon)));
            esperarAlguemBloqueadoNoInsertDePessoa();
            outraTransacao.commit();

            MvcTestResult resultado = cadastro.get(10, TimeUnit.SECONDS);
            assertThat(resultado).hasStatus(HttpStatus.CREATED);
            assertThat(resultado).bodyJson().extractingPath("$.nome").isEqualTo("Rita Primeira");
        }
        assertThat(pessoasComEmail(email)).isEqualTo(1L);
    }

    /** A corrida de verdade, sem controlar a ordem: qualquer que seja, o resultado é o mesmo. */
    @Test
    void doisCadastrosAoMesmoTempoEmMinisteriosDiferentesCriamUmaPessoaSo() throws Exception {
        String a = Ministerios.criar(mvc, "Ministério A");
        String b = Ministerios.criar(mvc, "Ministério B");
        String funcaoDoA = Funcoes.criar(mvc, a, "Cajón", "INSTRUMENTO");
        String funcaoDoB = Funcoes.criar(mvc, b, "Cajón", "INSTRUMENTO");
        String email = Ministeriados.emailUnico("rita");
        CountDownLatch largada = new CountDownLatch(1);

        List<CompletableFuture<MvcTestResult>> cadastros = List.of(
                CompletableFuture.supplyAsync(() -> cadastrarDepoisDa(largada, a, email, funcaoDoA)),
                CompletableFuture.supplyAsync(() -> cadastrarDepoisDa(largada, b, email, funcaoDoB)));
        largada.countDown();

        for (CompletableFuture<MvcTestResult> cadastro : cadastros) {
            assertThat(cadastro.get(10, TimeUnit.SECONDS)).hasStatus(HttpStatus.CREATED);
        }
        assertThat(pessoasComEmail(email)).isEqualTo(1L);
        assertThat(jdbc.queryForObject(
                "select count(*) from ministeriado m join pessoa p on p.id = m.pessoa_id where p.email = ?",
                Long.class, email)).isEqualTo(2L);
    }

    private MvcTestResult cadastrarDepoisDa(CountDownLatch largada, String ministerio, String email, String funcao) {
        try {
            largada.await();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
        return Ministeriados.cadastrar(mvc, ministerio, Ministeriados.corpo("Rita", email, "SERVO", funcao));
    }

    /** Consulta o PostgreSQL até ver uma sessão esperando um lock no {@code insert} de pessoa. */
    private void esperarAlguemBloqueadoNoInsertDePessoa() throws InterruptedException {
        Instant limite = Instant.now().plus(Duration.ofSeconds(10));
        while (Instant.now().isBefore(limite)) {
            Long bloqueados = jdbc.queryForObject("""
                    select count(*) from pg_stat_activity
                    where wait_event_type = 'Lock' and query like '%insert into pessoa%on conflict%'
                    """, Long.class);
            if (bloqueados != null && bloqueados > 0) {
                return;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("O cadastro não chegou a esperar pela outra transação.");
    }

    private Long pessoasComEmail(String email) {
        return jdbc.queryForObject("select count(*) from pessoa where email = ?", Long.class, email);
    }
}
