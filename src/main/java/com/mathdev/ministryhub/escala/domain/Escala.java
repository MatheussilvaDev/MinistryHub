package com.mathdev.ministryhub.escala.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.funcao.domain.TipoFuncao;
import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.repertorio.domain.MomentoLiturgico;
import com.mathdev.ministryhub.repertorio.domain.Musica;
import com.mathdev.ministryhub.repertorio.domain.Tom;
import com.mathdev.ministryhub.shared.domain.EntidadeAuditavel;
import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

/**
 * A escala de um evento: quem serve, em quais funções, e quais músicas, em que ordem e tom.
 *
 * <p>Por ministério ({@code @TenantId}). É a <b>raiz do agregado</b>: integrantes e músicas
 * mudam só pelos métodos daqui ({@code cascade = ALL, orphanRemoval = true}), que garantem:
 * <ul>
 *   <li>integrante novo é ministeriado ativo, uma vez só por escala, escalado só em funções que
 *       são dele e estão ativas (uma função desativada depois continua onde já estava);</li>
 *   <li>música e momento desativados não entram na escala (os que já estavam continuam);</li>
 *   <li>o vocalista de uma música é integrante com alguma função de voz nesta escala;</li>
 *   <li>o ciclo de vida: rascunho, publicada (com pelo menos um integrante) ou cancelada;</li>
 *   <li>escala cancelada não muda; escala já realizada (o {@code fim} passou) só aceita
 *       confirmação e observações.</li>
 * </ul>
 *
 * <p>"Agora" chega como parâmetro, do relógio do serviço, para que as regras de tempo sejam
 * testáveis sem esperar o relógio andar.
 */
@Entity
@Table(name = "escala")
public class Escala extends EntidadeAuditavel {

    public static final int TITULO_MIN = 2;
    public static final int TITULO_MAX = 120;
    public static final int LOCAL_MAX = 120;
    public static final int OBSERVACOES_MAX = 500;
    public static final Duration DURACAO_MAXIMA = Duration.ofHours(24);

    static final String CANCELADA = "Escala cancelada não pode ser alterada.";
    static final String JA_REALIZADA = "Escala já realizada não pode ser alterada.";
    static final String SEM_INTEGRANTES = "A escala precisa de pelo menos um integrante para ser publicada.";
    static final String SO_RASCUNHO_EXCLUI = "Só escala em rascunho pode ser excluída. Cancele-a.";
    static final String RASCUNHO_NAO_CANCELA = "Escala em rascunho não é cancelada. Exclua-a.";
    static final String MINISTERIADO_INATIVO = "Ministeriado inativo não pode ser escalado.";
    static final String JA_NA_ESCALA = "Este ministeriado já está na escala.";
    static final String INTEGRANTE_NAO_ENCONTRADO = "Integrante não encontrado nesta escala.";
    static final String VOCALISTA_INVALIDO = "O vocalista precisa ser integrante da escala com função de voz.";
    static final String VOCALISTA_EM_USO = "Este integrante é vocalista de uma música da escala. Troque o vocalista antes.";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Preenchido pelo Hibernate com o ministério da sessão ao inserir; nunca vem da requisição. */
    @TenantId
    @Column(name = "ministerio_id", nullable = false, updatable = false)
    private Long ministerioId;

    @Column(nullable = false, length = TITULO_MAX)
    private String titulo;

    @Column(nullable = false)
    private OffsetDateTime inicio;

    @Column(nullable = false)
    private OffsetDateTime fim;

    @Column(length = LOCAL_MAX)
    private @Nullable String local;

    @Column(length = OBSERVACOES_MAX)
    private @Nullable String observacoes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusEscala status;

    @OneToMany(mappedBy = "escala", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<EscalaIntegrante> integrantes = new ArrayList<>();

    @OneToMany(mappedBy = "escala", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordem")
    private List<EscalaMusica> musicas = new ArrayList<>();

    protected Escala() {
        // Exigido pelo JPA.
    }

    /** Nova escala, sempre em {@link StatusEscala#RASCUNHO}, sem integrantes nem músicas. */
    public static Escala criar(DadosEscala dados) {
        Escala escala = new Escala();
        escala.status = StatusEscala.RASCUNHO;
        escala.aplicar(dados);
        return escala;
    }

    /**
     * Troca os dados próprios, como chegam no {@code PUT}. Em escala já realizada, só as
     * observações podem mudar: os outros campos precisam vir iguais aos gravados.
     *
     * @throws RegraNegocioException se a escala estiver cancelada, ou realizada e algum campo
     *         além das observações mudar (409)
     */
    public void alterar(DadosEscala dados, OffsetDateTime agora) {
        exigirNaoCancelada();
        if (realizada(agora) && mudaAlemDasObservacoes(dados)) {
            throw new RegraNegocioException(JA_REALIZADA);
        }
        aplicar(dados);
    }

    /**
     * Publica a escala. Publicar de novo uma já publicada não muda nada.
     *
     * @throws RegraNegocioException se estiver cancelada, já realizada ou sem integrantes (409)
     */
    public void publicar(OffsetDateTime agora) {
        exigirEditavel(agora);
        if (integrantes.isEmpty()) {
            throw new RegraNegocioException(SEM_INTEGRANTES);
        }
        this.status = StatusEscala.PUBLICADA;
    }

    /**
     * Cancela a escala publicada, que fica no histórico. Cancelar de novo não muda nada.
     *
     * @throws RegraNegocioException se for rascunho (que se exclui) ou já realizada (409)
     */
    public void cancelar(OffsetDateTime agora) {
        if (status == StatusEscala.CANCELADA) {
            return;
        }
        if (status == StatusEscala.RASCUNHO) {
            throw new RegraNegocioException(RASCUNHO_NAO_CANCELA);
        }
        exigirEditavel(agora);
        this.status = StatusEscala.CANCELADA;
    }

    /**
     * Confere se a escala pode ser excluída: só rascunho, mesmo que a data já tenha passado (um
     * rascunho nunca foi publicado, então não é histórico).
     *
     * @throws RegraNegocioException se não for rascunho (409)
     */
    public void exigirExcluivel() {
        if (status != StatusEscala.RASCUNHO) {
            throw new RegraNegocioException(SO_RASCUNHO_EXCLUI);
        }
    }

    /**
     * Escala o ministeriado nas funções informadas. Ele nasce {@link Confirmacao#PENDENTE}, e a
     * confirmação dos outros integrantes não muda.
     *
     * @param ministeriado com as funções carregadas
     * @throws RegraNegocioException se a escala não puder mudar, se o ministeriado estiver inativo
     *         ou já estiver na escala, ou se alguma função não for dele ou estiver desativada (409)
     */
    public EscalaIntegrante adicionarIntegrante(Ministeriado ministeriado, List<Funcao> funcoes, OffsetDateTime agora) {
        exigirEditavel(agora);
        if (!ministeriado.isAtivo()) {
            throw new RegraNegocioException(MINISTERIADO_INATIVO);
        }
        if (integranteDoMinisteriado(ministeriado.getId()).isPresent()) {
            throw new RegraNegocioException(JA_NA_ESCALA);
        }
        validarFuncoesNovas(ministeriado, funcoes, null);

        EscalaIntegrante integrante = new EscalaIntegrante(this, ministeriado, funcoes);
        integrantes.add(integrante);
        return integrante;
    }

    /**
     * Troca as funções do integrante. As que ele já tinha nesta escala continuam valendo mesmo
     * que tenham sido desativadas ou tiradas do ministeriado depois; as novas seguem as regras
     * de {@link #adicionarIntegrante}. Um integrante inativo pode ter as funções trocadas: quem
     * decide se ele sai é o coordenador, avisado na escala.
     *
     * @throws RecursoNaoEncontradoException se o integrante não for desta escala (404)
     * @throws RegraNegocioException se a escala não puder mudar, se uma função nova não for dele
     *         ou estiver desativada, ou se ele perder a voz sendo vocalista de alguma música (409)
     */
    public void alterarFuncoesDoIntegrante(Long integranteId, List<Funcao> funcoes, OffsetDateTime agora) {
        exigirEditavel(agora);
        EscalaIntegrante integrante = integrante(integranteId);
        validarFuncoesNovas(integrante.getMinisteriado(), funcoes, integrante);
        boolean continuaComVoz = funcoes.stream().anyMatch(funcao -> funcao.getTipo() == TipoFuncao.VOZ);
        if (!continuaComVoz && ehVocalista(integrante)) {
            throw new RegraNegocioException(VOCALISTA_EM_USO);
        }
        integrante.substituirFuncoes(funcoes);
    }

    /**
     * Tira o integrante da escala. A confirmação dos outros não muda.
     *
     * @throws RecursoNaoEncontradoException se o integrante não for desta escala (404)
     * @throws RegraNegocioException se a escala não puder mudar ou se ele for vocalista de alguma
     *         música (409)
     */
    public void removerIntegrante(Long integranteId, OffsetDateTime agora) {
        exigirEditavel(agora);
        EscalaIntegrante integrante = integrante(integranteId);
        if (ehVocalista(integrante)) {
            throw new RegraNegocioException(VOCALISTA_EM_USO);
        }
        integrantes.remove(integrante);
    }

    /**
     * O coordenador registra a confirmação do integrante (no MVP 1 não há login). Vale também
     * em escala já realizada, para acertar quem foi; não vale em escala cancelada.
     *
     * @throws RecursoNaoEncontradoException se o integrante não for desta escala (404)
     * @throws RegraNegocioException se a escala estiver cancelada (409)
     */
    public void registrarConfirmacao(
            Long integranteId, Confirmacao confirmacao, @Nullable String motivo, Instant agora) {
        exigirNaoCancelada();
        integrante(integranteId).registrarConfirmacao(confirmacao, ConfirmacaoOrigem.COORDENADOR, motivo, agora);
    }

    /**
     * Substitui a lista inteira de músicas. A ordem é a posição na lista (1..n, sem buracos),
     * qualquer que seja a ordem pedida antes.
     *
     * <p>Tom de cada música: o informado; senão o do vocalista na música, se ele tiver um; senão
     * o tom original; senão fica vazio.
     *
     * <p><b>Por que as linhas são reaproveitadas pela posição.</b> A ordem é única na escala, e o
     * Hibernate grava os {@code insert} antes dos {@code delete}. Apagando a lista e criando outra,
     * a nova música 1 iria ao banco enquanto a antiga 1 ainda estivesse lá, e o índice único
     * recusaria. Por isso a linha da posição 1 continua sendo a 1 e só troca de música; as
     * posições a mais são inseridas no fim, e as que sobram são removidas do fim.
     *
     * <p>Tudo é conferido antes da primeira alteração: se algo for inválido, nada muda.
     *
     * @throws RegraNegocioException se a escala não puder mudar, se uma música ou um momento que
     *         ainda não estavam na escala estiverem desativados, ou se o vocalista não for
     *         integrante com função de voz (409)
     */
    public void definirMusicas(List<MusicaEscolhida> escolhidas, OffsetDateTime agora) {
        exigirEditavel(agora);
        Objects.requireNonNull(escolhidas, "escolhidas");
        List<Ministeriado> vocalistas = new ArrayList<>();
        for (MusicaEscolhida escolhida : escolhidas) {
            validarMusicaNova(escolhida);
            vocalistas.add(escolhida.vocalistaId() == null ? null : vocalista(escolhida.vocalistaId()));
        }

        for (int i = 0; i < escolhidas.size(); i++) {
            if (i == musicas.size()) {
                musicas.add(new EscalaMusica(this, i + 1));
            }
            MusicaEscolhida escolhida = escolhidas.get(i);
            Ministeriado vocalista = vocalistas.get(i);
            musicas.get(i).alterar(escolhida.musica(), escolhida.momento(), tomDe(escolhida, vocalista), vocalista);
        }
        musicas.subList(escolhidas.size(), musicas.size()).clear();
    }

    /** Se o evento já terminou: o {@code fim} não é depois de agora. */
    public boolean realizada(OffsetDateTime agora) {
        return !fim.isAfter(agora);
    }

    public boolean isCancelada() {
        return status == StatusEscala.CANCELADA;
    }

    /**
     * Mesma instância ou mesmo id, como {@code Ministeriado.mesmaFuncao}: a instância cobre as
     * funções ainda sem id (testes de unidade), o id cobre um proxy do Hibernate.
     */
    static boolean mesmaFuncao(Funcao a, Funcao b) {
        return a == b || (a.getId() != null && a.getId().equals(b.getId()));
    }

    private void exigirNaoCancelada() {
        if (status == StatusEscala.CANCELADA) {
            throw new RegraNegocioException(CANCELADA);
        }
    }

    /** Integrantes e músicas só mudam em escala não cancelada e ainda não realizada. */
    private void exigirEditavel(OffsetDateTime agora) {
        exigirNaoCancelada();
        if (realizada(agora)) {
            throw new RegraNegocioException(JA_REALIZADA);
        }
    }

    /**
     * Cada função precisa ser do ministeriado e estar ativa, a não ser que o integrante já a
     * tenha nesta escala ({@code atual}, na troca de funções).
     */
    private static void validarFuncoesNovas(
            Ministeriado ministeriado, List<Funcao> funcoes, @Nullable EscalaIntegrante atual) {
        validarLista(funcoes);
        for (Funcao funcao : funcoes) {
            if (atual != null && atual.temFuncao(funcao)) {
                continue;
            }
            if (ministeriado.tipoNaFuncao(funcao).isEmpty()) {
                throw new RegraNegocioException("A função " + funcao.getNome() + " não é deste ministeriado.");
            }
            if (!funcao.isAtiva()) {
                throw new RegraNegocioException(
                        "A função " + funcao.getNome() + " está desativada e não pode ser escalada.");
            }
        }
    }

    /** A API recusa os dois casos antes, com 400; aqui são erro de programação. */
    private static void validarLista(List<Funcao> funcoes) {
        Objects.requireNonNull(funcoes, "funcoes");
        if (funcoes.isEmpty()) {
            throw new IllegalArgumentException("O integrante precisa de pelo menos uma função.");
        }
        for (int i = 0; i < funcoes.size(); i++) {
            for (int j = i + 1; j < funcoes.size(); j++) {
                if (mesmaFuncao(funcoes.get(i), funcoes.get(j))) {
                    throw new IllegalArgumentException("A mesma função foi informada mais de uma vez.");
                }
            }
        }
    }

    private void validarMusicaNova(MusicaEscolhida escolhida) {
        Musica musica = escolhida.musica();
        if (!musica.isAtiva() && musicas.stream().noneMatch(atual -> mesmaMusica(atual.getMusica(), musica))) {
            throw new RegraNegocioException(
                    "A música " + musica.getTitulo() + " está desativada e não pode entrar na escala.");
        }
        MomentoLiturgico momento = escolhida.momento();
        if (momento != null && !momento.isAtivo() && !temMomento(momento)) {
            throw new RegraNegocioException(
                    "O momento " + momento.getNome() + " está desativado e não pode entrar na escala.");
        }
    }

    private boolean temMomento(MomentoLiturgico momento) {
        return musicas.stream().anyMatch(atual -> atual.getMomento() != null && mesmoMomento(atual.getMomento(), momento));
    }

    /** O ministeriado do vocalista, que precisa ser integrante com alguma função de voz nesta escala. */
    private Ministeriado vocalista(Long ministeriadoId) {
        return integranteDoMinisteriado(ministeriadoId)
                .filter(integrante -> integrante.temFuncaoDoTipo(TipoFuncao.VOZ))
                .map(EscalaIntegrante::getMinisteriado)
                .orElseThrow(() -> new RegraNegocioException(VOCALISTA_INVALIDO));
    }

    private static @Nullable Tom tomDe(MusicaEscolhida escolhida, @Nullable Ministeriado vocalista) {
        if (escolhida.tom() != null) {
            return escolhida.tom();
        }
        if (vocalista != null) {
            Optional<Tom> doVocalista = escolhida.musica().tomDoVocalista(vocalista.getId());
            if (doVocalista.isPresent()) {
                return doVocalista.get();
            }
        }
        return escolhida.musica().getTomOriginal();
    }

    private boolean ehVocalista(EscalaIntegrante integrante) {
        Long ministeriadoId = integrante.getMinisteriado().getId();
        return musicas.stream().anyMatch(musica -> musica.temVocalista(ministeriadoId));
    }

    private EscalaIntegrante integrante(Long integranteId) {
        return integrantes.stream()
                .filter(integrante -> integrante.getId() != null && integrante.getId().equals(integranteId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException(INTEGRANTE_NAO_ENCONTRADO));
    }

    private Optional<EscalaIntegrante> integranteDoMinisteriado(Long ministeriadoId) {
        return integrantes.stream().filter(integrante -> integrante.ehDoMinisteriado(ministeriadoId)).findFirst();
    }

    private static boolean mesmaMusica(Musica a, Musica b) {
        return a == b || (a.getId() != null && a.getId().equals(b.getId()));
    }

    private static boolean mesmoMomento(MomentoLiturgico a, MomentoLiturgico b) {
        return a == b || (a.getId() != null && a.getId().equals(b.getId()));
    }

    private boolean mudaAlemDasObservacoes(DadosEscala dados) {
        return !titulo.equals(tituloValido(dados.titulo()))
                || !inicio.isEqual(dados.inicio())
                || !fim.isEqual(dados.fim())
                || !Objects.equals(local, opcional(dados.local(), LOCAL_MAX, "Local"));
    }

    /** Valida tudo antes de alterar o primeiro campo: se algo for inválido, nada muda. */
    private void aplicar(DadosEscala dados) {
        String tituloValido = tituloValido(dados.titulo());
        validarPeriodo(dados.inicio(), dados.fim());
        String localValido = opcional(dados.local(), LOCAL_MAX, "Local");
        String observacoesValidas = opcional(dados.observacoes(), OBSERVACOES_MAX, "Observações");

        this.titulo = tituloValido;
        this.inicio = dados.inicio();
        this.fim = dados.fim();
        this.local = localValido;
        this.observacoes = observacoesValidas;
    }

    /**
     * A API já valida o corpo antes de chegar aqui (ver {@code SalvarEscalaRequest}); estas
     * checagens garantem a regra para qualquer outro chamador, por isso um valor inválido aqui é
     * erro de programação.
     */
    private static String tituloValido(String titulo) {
        Objects.requireNonNull(titulo, "titulo");
        String limpo = titulo.strip();
        if (limpo.length() < TITULO_MIN || limpo.length() > TITULO_MAX) {
            throw new IllegalArgumentException(
                    "Título da escala deve ter entre " + TITULO_MIN + " e " + TITULO_MAX + " caracteres.");
        }
        return limpo;
    }

    private static void validarPeriodo(OffsetDateTime inicio, OffsetDateTime fim) {
        Objects.requireNonNull(inicio, "inicio");
        Objects.requireNonNull(fim, "fim");
        if (!fim.isAfter(inicio)) {
            throw new IllegalArgumentException("O fim da escala deve ser depois do início.");
        }
        if (Duration.between(inicio, fim).compareTo(DURACAO_MAXIMA) > 0) {
            throw new IllegalArgumentException("A escala deve durar no máximo 24 horas.");
        }
    }

    /** Texto opcional: em branco vira {@code null}; senão, sem espaços nas pontas e até {@code max}. */
    private static @Nullable String opcional(@Nullable String texto, int max, String campo) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpo = texto.strip();
        if (limpo.length() > max) {
            throw new IllegalArgumentException(campo + " deve ter no máximo " + max + " caracteres.");
        }
        return limpo;
    }

    public Long getId() {
        return id;
    }

    public Long getMinisterioId() {
        return ministerioId;
    }

    public String getTitulo() {
        return titulo;
    }

    public OffsetDateTime getInicio() {
        return inicio;
    }

    public OffsetDateTime getFim() {
        return fim;
    }

    public @Nullable String getLocal() {
        return local;
    }

    public @Nullable String getObservacoes() {
        return observacoes;
    }

    public StatusEscala getStatus() {
        return status;
    }

    /** Só leitura: os integrantes mudam pelos métodos da escala. */
    public List<EscalaIntegrante> getIntegrantes() {
        return Collections.unmodifiableList(integrantes);
    }

    /** Só leitura, pela ordem: as músicas mudam por {@link #definirMusicas}. */
    public List<EscalaMusica> getMusicas() {
        return Collections.unmodifiableList(musicas);
    }
}
