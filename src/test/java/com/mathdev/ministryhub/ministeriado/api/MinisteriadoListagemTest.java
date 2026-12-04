package com.mathdev.ministryhub.ministeriado.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.mathdev.ministryhub.shared.tenant.TenantFilter;
import com.mathdev.ministryhub.support.AbstractIntegrationTest;
import com.mathdev.ministryhub.support.Funcoes;
import com.mathdev.ministryhub.support.Ministeriados;
import com.mathdev.ministryhub.support.Ministerios;

/**
 * Caso 10 da spec: filtros, paginação e ordem da listagem. Cada teste parte de um ministério
 * novo com três ministeriados:
 * <ul>
 *   <li>João: Coral como {@code SERVO};</li>
 *   <li>Maria: Coral como {@code SERVO} e Cajón em {@code PREPARACAO};</li>
 *   <li>Ana: Cajón como {@code SERVO}, inativa.</li>
 * </ul>
 */
@AutoConfigureMockMvc
class MinisteriadoListagemTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    private String ministerio;
    private String coral;

    @BeforeEach
    void criarMinisteriados() {
        ministerio = Ministerios.criar(mvc, "Ministério de Música");
        coral = Funcoes.criar(mvc, ministerio, "Coral", "VOZ");
        String cajon = Funcoes.criar(mvc, ministerio, "Cajón", "INSTRUMENTO");

        Ministeriados.criar(mvc, ministerio, "João", Ministeriados.emailUnico("joao"), coral);
        assertThat(Ministeriados.cadastrar(mvc, ministerio, """
                {"nome": "Maria", "email": "%s", "funcoes": [
                  {"funcaoId": %s, "tipoMinisteriado": "SERVO"},
                  {"funcaoId": %s, "tipoMinisteriado": "PREPARACAO"}
                ]}
                """.formatted(Ministeriados.emailUnico("maria"), coral, cajon)))
                .hasStatus(HttpStatus.CREATED);
        String ana = Ministeriados.criar(mvc, ministerio, "Ana", Ministeriados.emailUnico("ana"), cajon);
        assertThat(mvc.patch().uri("/api/v1/ministeriados/{id}/status", ana)
                .header(TenantFilter.CABECALHO, ministerio)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"INATIVO\"}"))
                .hasStatus(HttpStatus.OK);
    }

    @Test
    void semFiltroListaTodosPorNomeComFuncoesEPodeExcluir() {
        MvcTestResult resultado = listar("");

        assertThat(resultado).hasStatus(HttpStatus.OK);
        assertThat(resultado).bodyJson().extractingPath("$.conteudo[*].nome").asArray()
                .containsExactly("Ana", "João", "Maria");
        assertThat(resultado).bodyJson().extractingPath("$.conteudo[2].funcoes[*].nome").asArray()
                .containsExactly("Cajón", "Coral");
        assertThat(resultado).bodyJson().extractingPath("$.conteudo[*].podeExcluir").asArray()
                .containsOnly(true);
        assertThat(resultado).bodyJson().extractingPath("$.pagina").isEqualTo(0);
        assertThat(resultado).bodyJson().extractingPath("$.tamanho").isEqualTo(20);
        assertThat(resultado).bodyJson().extractingPath("$.totalElementos").isEqualTo(3);
    }

    @Test
    void nomeSemAcentoEMaiusculasEncontraJoao() {
        assertThat(listar("nome=JOAO")).bodyJson().extractingPath("$.conteudo[*].nome").asArray()
                .containsExactly("João");
    }

    @Test
    void curingaDoLikeDigitadoValeComoTexto() {
        assertThat(listar("nome=%25")).bodyJson().extractingPath("$.totalElementos").isEqualTo(0);
    }

    @Test
    void filtroPorFuncao() {
        assertThat(listar("funcaoId=" + coral)).bodyJson().extractingPath("$.conteudo[*].nome").asArray()
                .containsExactly("João", "Maria");
    }

    @Test
    void filtroPorTipoEmQualquerFuncao() {
        assertThat(listar("tipo=PREPARACAO")).bodyJson().extractingPath("$.conteudo[*].nome").asArray()
                .containsExactly("Maria");
    }

    @Test
    void filtroPorTipoNaFuncaoInformada() {
        assertThat(listar("tipo=PREPARACAO&funcaoId=" + coral)).bodyJson()
                .extractingPath("$.totalElementos").isEqualTo(0);
        assertThat(listar("tipo=SERVO&funcaoId=" + coral)).bodyJson().extractingPath("$.conteudo[*].nome").asArray()
                .containsExactly("João", "Maria");
    }

    @Test
    void filtroPorStatus() {
        assertThat(listar("status=INATIVO")).bodyJson().extractingPath("$.conteudo[*].nome").asArray()
                .containsExactly("Ana");
        assertThat(listar("status=ATIVO&nome=a")).bodyJson().extractingPath("$.conteudo[*].nome").asArray()
                .containsExactly("João", "Maria");
    }

    @Test
    void paginacao() {
        MvcTestResult segunda = listar("size=2&page=1");

        assertThat(segunda).bodyJson().extractingPath("$.conteudo[*].nome").asArray().containsExactly("Maria");
        assertThat(segunda).bodyJson().extractingPath("$.pagina").isEqualTo(1);
        assertThat(segunda).bodyJson().extractingPath("$.tamanho").isEqualTo(2);
        assertThat(segunda).bodyJson().extractingPath("$.totalElementos").isEqualTo(3);
        assertThat(segunda).bodyJson().extractingPath("$.totalPaginas").isEqualTo(2);
    }

    @Test
    void tamanhoAcimaDe100OuStatusInvalidoDao400() {
        assertThat(listar("size=101")).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.errors.size").isEqualTo("Deve ser menor ou igual a 100.");
        assertThat(listar("status=SUMIDO")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private MvcTestResult listar(String filtros) {
        return mvc.get().uri("/api/v1/ministeriados?" + filtros).header(TenantFilter.CABECALHO, ministerio).exchange();
    }
}
