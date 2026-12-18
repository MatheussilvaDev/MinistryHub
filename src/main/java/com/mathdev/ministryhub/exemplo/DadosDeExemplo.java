package com.mathdev.ministryhub.exemplo;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.mathdev.ministryhub.escala.application.EscalaService;
import com.mathdev.ministryhub.escala.application.MusicaSolicitada;
import com.mathdev.ministryhub.escala.domain.Confirmacao;
import com.mathdev.ministryhub.escala.domain.DadosEscala;
import com.mathdev.ministryhub.escala.domain.Escala;
import com.mathdev.ministryhub.escala.domain.EscalaIntegrante;
import com.mathdev.ministryhub.funcao.application.FuncaoService;
import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.ministeriado.application.DadosMinisteriado;
import com.mathdev.ministryhub.ministeriado.application.DadosMinisteriado.FuncaoSolicitada;
import com.mathdev.ministryhub.ministeriado.application.MinisteriadoService;
import com.mathdev.ministryhub.ministeriado.domain.TipoMinisteriado;
import com.mathdev.ministryhub.ministerio.application.MinisterioService;
import com.mathdev.ministryhub.ministerio.domain.Ministerio;
import com.mathdev.ministryhub.ministerio.infra.MinisterioRepository;
import com.mathdev.ministryhub.repertorio.application.MusicaService;
import com.mathdev.ministryhub.repertorio.application.TemaService;
import com.mathdev.ministryhub.repertorio.domain.DadosMusica;
import com.mathdev.ministryhub.repertorio.domain.Tema;
import com.mathdev.ministryhub.repertorio.domain.Tom;
import com.mathdev.ministryhub.shared.infra.RelogioConfig;
import com.mathdev.ministryhub.shared.tenant.TenantContext;

/**
 * Carrega os dados do protótipo visual (ministério Maranathá, ministeriados, repertório e
 * escalas) para testar o app à mão. Só existe com o perfil {@code exemplo}, nunca em produção:
 *
 * <pre>./mvnw spring-boot:run -Dspring-boot.run.profiles=exemplo</pre>
 *
 * <p><b>Pelos serviços, não por SQL.</b> Os dados passam pelas mesmas regras da API (funções e
 * temas padrão do ministério novo, tom do vocalista, avisos da escala), então não ficam num
 * estado que o app não produziria. O ministério da vez vai no {@link TenantContext}, como o
 * {@code TenantFilter} faz numa requisição; cada chamada de serviço abre a própria transação,
 * já com o ministério certo.
 *
 * <p><b>Datas relativas a hoje.</b> A primeira escala é no próximo domingo; as outras, 4, 7 e 11
 * dias depois dela (como no protótipo: domingo, quinta de Natal, domingo e véspera de Ano Novo).
 *
 * <p><b>Roda uma vez.</b> Se o ministério de exemplo já existe, só mostra o id no log. Para
 * carregar de novo do zero, apague o banco ({@code docker compose down -v}).
 */
@Component
@Profile("exemplo")
public class DadosDeExemplo implements ApplicationRunner {

    public static final String MINISTERIO = "Maranathá (exemplo)";
    static final String OUTRO_MINISTERIO = "Ministério Jovem (exemplo)";

    private static final Logger log = LoggerFactory.getLogger(DadosDeExemplo.class);

    /** Temas do protótipo que não estão entre os padrão, na ordem em que entram depois deles. */
    private static final List<String> TEMAS_EXTRAS = List.of(
            "Entrada", "Ato penitencial", "Glória", "Ofertório", "Comunhão", "Final", "Louvor", "Natal");

    private final MinisterioRepository ministerios;
    private final MinisterioService ministerioService;
    private final FuncaoService funcaoService;
    private final TemaService temaService;
    private final MinisteriadoService ministeriadoService;
    private final MusicaService musicaService;
    private final EscalaService escalaService;
    private final Clock relogio;

    /** Ids do ministério da vez, pelo nome, para escrever os dados como no protótipo. */
    private final Map<String, Long> funcoes = new HashMap<>();
    private final Map<String, Long> temas = new HashMap<>();
    private final Map<String, Long> pessoas = new HashMap<>();
    private final Map<String, Long> musicas = new HashMap<>();

    DadosDeExemplo(
            MinisterioRepository ministerios,
            MinisterioService ministerioService,
            FuncaoService funcaoService,
            TemaService temaService,
            MinisteriadoService ministeriadoService,
            MusicaService musicaService,
            EscalaService escalaService,
            Clock relogio) {
        this.ministerios = ministerios;
        this.ministerioService = ministerioService;
        this.funcaoService = funcaoService;
        this.temaService = temaService;
        this.ministeriadoService = ministeriadoService;
        this.musicaService = musicaService;
        this.escalaService = escalaService;
        this.relogio = relogio;
    }

    @Override
    public void run(ApplicationArguments args) {
        Long id = carregar();
        log.info("""

                ===== Dados de exemplo =====
                Ministério "{}": id {}
                Abra http://localhost:4200/m/{} ou informe o código {} na tela inicial do app.
                ============================""", MINISTERIO, id, id, id);
    }

    /** Cria os dados, se ainda não existem, e devolve o id do ministério de exemplo. */
    public Long carregar() {
        Optional<Ministerio> existente = ministerios.findFirstByNomeOrderByIdAsc(MINISTERIO);
        if (existente.isPresent()) {
            log.info("O ministério de exemplo já existe; nada foi criado.");
            return existente.get().getId();
        }
        LocalDate domingo = LocalDate.now(relogio).with(TemporalAdjusters.next(DayOfWeek.SUNDAY));
        Long maranatha = ministerioService.criar(MINISTERIO).getId();
        Long jovem = ministerioService.criar(OUTRO_MINISTERIO).getId();
        try {
            noMinisterio(maranatha);
            carregarMaranatha(domingo);
            noMinisterio(jovem);
            carregarMinisterioJovem(domingo);
        } finally {
            TenantContext.limpar();
        }
        return maranatha;
    }

    private void carregarMaranatha(LocalDate domingo) {
        for (int i = 0; i < TEMAS_EXTRAS.size(); i++) {
            temaService.criar(TEMAS_EXTRAS.get(i), 9 + i);
        }
        lerFuncoesETemas();
        LocalDate hoje = LocalDate.now(relogio);

        ministeriado("Ana Souza", "ana.souza@example.com", hoje.minusYears(4), TipoMinisteriado.SERVO, "Voz");
        ministeriado("Bruno Lima", "bruno.lima@example.com", hoje.minusYears(3), TipoMinisteriado.SERVO, "Violão", "Voz");
        ministeriado("Carla Ribeiro", "carla.ribeiro@example.com", hoje.minusYears(2), TipoMinisteriado.SERVO, "Voz");
        ministeriado("Diego Martins", "diego.martins@example.com", hoje.minusYears(2), TipoMinisteriado.SERVO, "Bateria");
        ministeriado("Júlia Prado", "julia.prado@example.com", hoje.minusYears(1), TipoMinisteriado.SERVO, "Teclado", "Voz");
        ministeriado("Rafael Costa", "rafael.costa@example.com", hoje.minusYears(1), TipoMinisteriado.SERVO, "Teclado");
        ministeriado("Lucas Almeida", "lucas.almeida@example.com", hoje.minusMonths(10), TipoMinisteriado.SERVO, "Baixo");
        ministeriado("Mariana Alves", "mariana.alves@example.com", hoje.minusMonths(8), TipoMinisteriado.SERVO, "Voz");
        ministeriado("Pedro Santos", "pedro.santos@example.com", hoje.minusMonths(2), TipoMinisteriado.PREPARACAO, "Guitarra");
        ministeriado("Beatriz Rocha", "beatriz.rocha@example.com", hoje.minusMonths(1), TipoMinisteriado.PREPARACAO, "Voz");

        musica("Noite de Paz", "Franz Gruber", "G", "Entrada", "Natal");
        musica("Senhor, tende piedade", "Ministério Maranathá", "D", "Ato penitencial", "Perdão/Misericórdia");
        musica("Glória a Deus nas alturas", "Tradicional", "A", "Glória");
        musica("Eis o mistério da fé", "Tradicional", "C", "Ofertório");
        musica("Corpo e Sangue", "Ministério Maranathá", "E", "Comunhão");
        musica("Maria, mãe de Jesus", "Tradicional", "F", "Final", "Marianas");
        musica("Te louvarei", "Tradicional", "Bb", "Louvor");
        musica("Ao único", "Tradicional", "D", "Adoração");
        musicaService.alterarStatus(musicas.get("Ao único"), false);
        musicaService.definirTom(musicas.get("Te louvarei"), pessoas.get("Carla Ribeiro"), Tom.de("G"));

        carregarMissaDeDomingo(domingo);
        carregarMissaDeNatal(domingo.plusDays(4));

        Escala domingoSeguinte = escala("Missa de domingo", domingo.plusDays(7), 19, 2, "Igreja Matriz");
        integrante(domingoSeguinte, "Júlia Prado", "Voz");
        integrante(domingoSeguinte, "Pedro Santos", "Guitarra");
        integrante(domingoSeguinte, "Mariana Alves", "Voz");

        escala("Vigília de Ano Novo", domingo.plusDays(11), 22, 3, "Capela São José");
    }

    /** A escala da tela do protótipo: rascunho, 5 de 7 confirmados, uma recusa e 6 músicas. */
    private void carregarMissaDeDomingo(LocalDate dia) {
        Escala escala = escala("Missa de domingo", dia, 19, 2, "Igreja Matriz");
        Long ana = integrante(escala, "Ana Souza", "Voz");
        integrante(escala, "Bruno Lima", "Violão");
        Long carla = integrante(escala, "Carla Ribeiro", "Voz");
        Long diego = integrante(escala, "Diego Martins", "Bateria");
        Long julia = integrante(escala, "Júlia Prado", "Teclado");
        Long lucas = integrante(escala, "Lucas Almeida", "Baixo");
        Long mariana = integrante(escala, "Mariana Alves", "Voz");

        for (Long confirmado : List.of(ana, carla, julia, lucas, mariana)) {
            escalaService.registrarConfirmacao(escala.getId(), confirmado, Confirmacao.CONFIRMADO, null);
        }
        escalaService.registrarConfirmacao(escala.getId(), diego, Confirmacao.RECUSADO, "Viagem em família");

        Long vocalista = pessoas.get("Ana Souza");
        escalaService.definirMusicas(escala.getId(), List.of(
                musicaNaEscala("Noite de Paz", "Entrada", vocalista),
                musicaNaEscala("Senhor, tende piedade", "Ato penitencial", vocalista),
                musicaNaEscala("Glória a Deus nas alturas", "Glória", vocalista),
                musicaNaEscala("Eis o mistério da fé", "Ofertório", vocalista),
                musicaNaEscala("Corpo e Sangue", "Comunhão", vocalista),
                musicaNaEscala("Maria, mãe de Jesus", "Final", vocalista)));
    }

    /** Publicada, com o teclado ainda sem confirmar. */
    private void carregarMissaDeNatal(LocalDate dia) {
        Escala escala = escala("Missa de Natal", dia, 20, 2, "Igreja Matriz");
        Long ana = integrante(escala, "Ana Souza", "Voz");
        Long bruno = integrante(escala, "Bruno Lima", "Violão");
        Long carla = integrante(escala, "Carla Ribeiro", "Voz");
        integrante(escala, "Rafael Costa", "Teclado");
        Long lucas = integrante(escala, "Lucas Almeida", "Baixo");

        Long vocalista = pessoas.get("Carla Ribeiro");
        escalaService.definirMusicas(escala.getId(), List.of(
                musicaNaEscala("Noite de Paz", "Natal", vocalista),
                musicaNaEscala("Glória a Deus nas alturas", "Glória", vocalista),
                musicaNaEscala("Corpo e Sangue", "Comunhão", vocalista),
                musicaNaEscala("Te louvarei", "Louvor", vocalista)));
        escalaService.publicar(escala.getId());
        for (Long confirmado : List.of(ana, bruno, carla, lucas)) {
            escalaService.registrarConfirmacao(escala.getId(), confirmado, Confirmacao.CONFIRMADO, null);
        }
    }

    /**
     * Bruno também toca no ministério jovem, no mesmo domingo, das 18h às 20h: a escala do
     * Maranathá mostra o aviso de conflito com outro ministério, como no protótipo.
     */
    private void carregarMinisterioJovem(LocalDate domingo) {
        lerFuncoesETemas();
        ministeriado("Bruno Lima", "bruno.lima@example.com", LocalDate.now(relogio).minusYears(1),
                TipoMinisteriado.SERVO, "Violão");
        Escala escala = escala("Encontro de jovens", domingo, 18, 2, "Salão paroquial");
        integrante(escala, "Bruno Lima", "Violão");
        escalaService.publicar(escala.getId());
    }

    private void noMinisterio(Long ministerioId) {
        TenantContext.definir(ministerioId);
        funcoes.clear();
        temas.clear();
        pessoas.clear();
        musicas.clear();
    }

    private void lerFuncoesETemas() {
        for (Funcao funcao : funcaoService.listar(null)) {
            funcoes.put(funcao.getNome(), funcao.getId());
        }
        for (Tema tema : temaService.listar(null)) {
            temas.put(tema.getNome(), tema.getId());
        }
    }

    private void ministeriado(
            String nome, String email, LocalDate entrada, TipoMinisteriado tipo, String... nomesDasFuncoes) {
        List<FuncaoSolicitada> solicitadas = Arrays.stream(nomesDasFuncoes)
                .map(funcao -> new FuncaoSolicitada(id(funcoes, funcao), tipo))
                .toList();
        DadosMinisteriado dados = new DadosMinisteriado(nome, email, entrada, null, solicitadas);
        pessoas.put(nome, ministeriadoService.criar(dados).ministeriado().getId());
    }

    private void musica(String titulo, String artista, String tom, String... nomesDosTemas) {
        DadosMusica dados = new DadosMusica(titulo, artista, Tom.de(tom), null, null, null);
        List<Long> temaIds = Arrays.stream(nomesDosTemas).map(tema -> id(temas, tema)).toList();
        musicas.put(titulo, musicaService.criar(dados, temaIds).musica().getId());
    }

    private Escala escala(String titulo, LocalDate dia, int hora, int duracaoEmHoras, String local) {
        OffsetDateTime inicio = dia.atTime(hora, 0).atZone(RelogioConfig.FUSO).toOffsetDateTime();
        DadosEscala dados = new DadosEscala(titulo, inicio, inicio.plusHours(duracaoEmHoras), local, null);
        return escalaService.criar(dados).escala();
    }

    /** Adiciona o ministeriado e devolve o id do integrante, que a confirmação usa. */
    private Long integrante(Escala escala, String nome, String funcao) {
        Long ministeriadoId = id(pessoas, nome);
        Escala atualizada = escalaService
                .adicionarIntegrante(escala.getId(), ministeriadoId, List.of(id(funcoes, funcao)))
                .escala();
        return atualizada.getIntegrantes().stream()
                .filter(integrante -> ministeriadoId.equals(integrante.getMinisteriado().getId()))
                .map(EscalaIntegrante::getId)
                .findFirst()
                .orElseThrow();
    }

    private MusicaSolicitada musicaNaEscala(String titulo, String tema, @Nullable Long vocalistaId) {
        return new MusicaSolicitada(id(musicas, titulo), id(temas, tema), null, vocalistaId);
    }

    private static Long id(Map<String, Long> ids, String nome) {
        Long id = ids.get(nome);
        if (id == null) {
            throw new IllegalStateException("Dado de exemplo sem id: " + nome);
        }
        return id;
    }
}
