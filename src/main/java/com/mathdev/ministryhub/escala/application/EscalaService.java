package com.mathdev.ministryhub.escala.application;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.escala.domain.Aviso;
import com.mathdev.ministryhub.escala.domain.AvisosDaEscala;
import com.mathdev.ministryhub.escala.domain.ConflitoHorario;
import com.mathdev.ministryhub.escala.domain.Confirmacao;
import com.mathdev.ministryhub.escala.domain.DadosEscala;
import com.mathdev.ministryhub.escala.domain.Escala;
import com.mathdev.ministryhub.escala.domain.EscalaIntegrante;
import com.mathdev.ministryhub.escala.domain.EscalaMusica;
import com.mathdev.ministryhub.escala.domain.MusicaEscolhida;
import com.mathdev.ministryhub.escala.domain.StatusEscala;
import com.mathdev.ministryhub.escala.infra.ConflitoHorarioEntreMinisteriosConsulta;
import com.mathdev.ministryhub.escala.infra.EscalaEspecificacoes;
import com.mathdev.ministryhub.escala.infra.EscalaRepository;
import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.funcao.infra.FuncaoRepository;
import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.ministeriado.infra.MinisteriadoRepository;
import com.mathdev.ministryhub.repertorio.domain.MomentoLiturgico;
import com.mathdev.ministryhub.repertorio.domain.Musica;
import com.mathdev.ministryhub.repertorio.infra.MomentoLiturgicoRepository;
import com.mathdev.ministryhub.repertorio.infra.MusicaRepository;
import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

/**
 * Casos de uso da escala, sempre dentro do ministério da requisição: escala, ministeriado,
 * função, música e momento de outro ministério simplesmente não são encontrados. As regras ficam
 * na {@link Escala}; aqui ficam as buscas, o relógio e os avisos.
 *
 * <p>Um id que vem na rota e não existe dá 404; um que vem no corpo dá 409, porque o problema
 * está no conteúdo do pedido (como as funções do ministeriado e os momentos da música).
 *
 * <p>Como nos outros serviços, nos métodos que alteram vêm primeiro as consultas e depois as
 * alterações, por causa do flush automático do Hibernate antes de cada consulta. Os métodos
 * que alteram terminam com {@code flush}: os integrantes e músicas novos ganham id antes da
 * resposta, e uma violação no banco sai daqui como 409, e não no commit.
 */
@Service
public class EscalaService {

    static final String NAO_ENCONTRADA = "Escala não encontrada.";
    static final String MUSICA_NAO_ENCONTRADA = "Música não encontrada.";

    /** Pela data; o id desempata escalas no mesmo horário, para a ordem não mudar entre páginas. */
    private static final Sort ORDEM = Sort.by("inicio", "id");

    private final EscalaRepository repositorio;
    private final MinisteriadoRepository ministeriados;
    private final FuncaoRepository funcoes;
    private final MusicaRepository musicas;
    private final MomentoLiturgicoRepository momentos;
    private final ConflitoHorarioEntreMinisteriosConsulta outrosMinisterios;
    private final Clock relogio;

    public EscalaService(
            EscalaRepository repositorio,
            MinisteriadoRepository ministeriados,
            FuncaoRepository funcoes,
            MusicaRepository musicas,
            MomentoLiturgicoRepository momentos,
            ConflitoHorarioEntreMinisteriosConsulta outrosMinisterios,
            Clock relogio) {
        this.repositorio = repositorio;
        this.ministeriados = ministeriados;
        this.funcoes = funcoes;
        this.musicas = musicas;
        this.momentos = momentos;
        this.outrosMinisterios = outrosMinisterios;
        this.relogio = relogio;
    }

    /**
     * Uma página de escalas, pela data de início. As datas são dias inteiros no fuso do
     * ministério: {@code de} conta desde 0h, {@code ate} até 23h59 do dia.
     *
     * @param de sem valor, hoje: a listagem padrão mostra o que vem pela frente
     * @param ate sem valor, sem limite
     */
    @Transactional(readOnly = true)
    public Page<Escala> listar(
            @Nullable LocalDate de,
            @Nullable LocalDate ate,
            @Nullable StatusEscala status,
            @Nullable Long ministeriadoId,
            int pagina,
            int tamanho) {

        LocalDate primeiroDia = de != null ? de : LocalDate.now(relogio);
        OffsetDateTime aPartirDe = inicioDoDia(primeiroDia);
        OffsetDateTime antesDe = ate == null ? null : inicioDoDia(ate.plusDays(1));
        return repositorio.findAll(
                EscalaEspecificacoes.filtradoPor(aPartirDe, antesDe, status, ministeriadoId),
                PageRequest.of(pagina, tamanho, ORDEM));
    }

    @Transactional(readOnly = true)
    public EscalaDetalhe buscar(Long id) {
        return detalhe(buscarCompleta(id));
    }

    @Transactional
    public EscalaDetalhe criar(DadosEscala dados) {
        return salvo(repositorio.save(Escala.criar(dados)));
    }

    @Transactional
    public EscalaDetalhe alterar(Long id, DadosEscala dados) {
        Escala escala = buscarCompleta(id);
        escala.alterar(dados, agora());
        return salvo(escala);
    }

    /** Só rascunho; os integrantes e as músicas saem junto (cascade). */
    @Transactional
    public void excluir(Long id) {
        Escala escala = buscarCompleta(id);
        escala.exigirExcluivel();
        repositorio.delete(escala);
        repositorio.flush();
    }

    @Transactional
    public EscalaDetalhe publicar(Long id) {
        Escala escala = buscarCompleta(id);
        escala.publicar(agora());
        return salvo(escala);
    }

    @Transactional
    public EscalaDetalhe cancelar(Long id) {
        Escala escala = buscarCompleta(id);
        escala.cancelar(agora());
        return salvo(escala);
    }

    @Transactional
    public EscalaDetalhe adicionarIntegrante(Long id, Long ministeriadoId, List<Long> funcaoIds) {
        Escala escala = buscarCompleta(id);
        Ministeriado ministeriado = ministeriados.buscarCompleto(ministeriadoId)
                .orElseThrow(() -> new RegraNegocioException("Ministeriado " + ministeriadoId + " não encontrado."));
        List<Funcao> funcoesPedidas = funcoesDoMinisterio(funcaoIds);
        escala.adicionarIntegrante(ministeriado, funcoesPedidas, agora());
        return salvo(escala);
    }

    @Transactional
    public EscalaDetalhe alterarIntegrante(Long id, Long integranteId, List<Long> funcaoIds) {
        Escala escala = buscarCompleta(id);
        List<Funcao> funcoesPedidas = funcoesDoMinisterio(funcaoIds);
        escala.alterarFuncoesDoIntegrante(integranteId, funcoesPedidas, agora());
        return salvo(escala);
    }

    @Transactional
    public EscalaDetalhe removerIntegrante(Long id, Long integranteId) {
        Escala escala = buscarCompleta(id);
        escala.removerIntegrante(integranteId, agora());
        return salvo(escala);
    }

    /** A data da confirmação vai em microssegundos, a precisão do {@code timestamptz}. */
    @Transactional
    public EscalaDetalhe registrarConfirmacao(
            Long id, Long integranteId, Confirmacao confirmacao, @Nullable String motivo) {
        Escala escala = buscarCompleta(id);
        Instant agora = relogio.instant().truncatedTo(ChronoUnit.MICROS);
        escala.registrarConfirmacao(integranteId, confirmacao, motivo, agora);
        return salvo(escala);
    }

    /**
     * Substitui as músicas da escala. As músicas vêm com os tons por vocalista, que a escala
     * usa como tom padrão.
     */
    @Transactional
    public EscalaDetalhe definirMusicas(Long id, List<MusicaSolicitada> solicitadas) {
        Escala escala = buscarCompleta(id);
        Map<Long, Musica> musicasPorId = musicasDoMinisterio(solicitadas);
        Map<Long, MomentoLiturgico> momentosPorId = momentosDoMinisterio(solicitadas);

        List<MusicaEscolhida> escolhidas = new ArrayList<>();
        for (MusicaSolicitada solicitada : solicitadas) {
            MomentoLiturgico momento = solicitada.momentoId() == null ? null : momentosPorId.get(solicitada.momentoId());
            escolhidas.add(new MusicaEscolhida(
                    musicasPorId.get(solicitada.musicaId()), momento, solicitada.tom(), solicitada.vocalistaId()));
        }
        escala.definirMusicas(escolhidas, agora());
        return salvo(escala);
    }

    /**
     * Histórico da música: em que escalas publicadas, já realizadas, ela foi tocada, da mais
     * recente para a mais antiga.
     *
     * @throws RecursoNaoEncontradoException se a música não for do ministério (404)
     */
    @Transactional(readOnly = true)
    public Page<EscalaMusica> execucoes(Long musicaId, int pagina, int tamanho) {
        if (!musicas.existsById(musicaId)) {
            throw new RecursoNaoEncontradoException(MUSICA_NAO_ENCONTRADA);
        }
        return repositorio.execucoesDaMusica(musicaId, agora(), PageRequest.of(pagina, tamanho));
    }

    /**
     * A escala com tudo que a resposta e as regras usam, em quatro consultas fixas: integrantes
     * (com pessoa), as funções deles na escala, as músicas (com momento e vocalista) e as funções
     * de cada ministeriado (para o tipo, servo ou em preparação, e as regras de função).
     */
    private Escala buscarCompleta(Long id) {
        Escala escala = repositorio.buscarComIntegrantes(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(NAO_ENCONTRADA));
        repositorio.carregarFuncoesDosIntegrantes(id);
        repositorio.carregarMusicas(id);
        List<Long> ministeriadoIds = ministeriadoIds(escala);
        if (!ministeriadoIds.isEmpty()) {
            ministeriados.carregarFuncoes(ministeriadoIds);
        }
        return escala;
    }

    private EscalaDetalhe salvo(Escala escala) {
        repositorio.flush();
        return detalhe(escala);
    }

    /** Escala cancelada não tem avisos; nas outras, duas consultas: no ministério e fora dele. */
    private EscalaDetalhe detalhe(Escala escala) {
        OffsetDateTime agora = agora();
        if (escala.isCancelada() || escala.getIntegrantes().isEmpty()) {
            List<Aviso> avisos = AvisosDaEscala.calcular(escala, List.of(), Set.of(), relogio.getZone());
            return new EscalaDetalhe(escala, avisos, escala.realizada(agora));
        }
        List<ConflitoHorario> conflitos = repositorio.conflitosDeHorario(
                ministeriadoIds(escala), escala.getId(), escala.getInicio(), escala.getFim());
        List<Long> pessoaIds = escala.getIntegrantes().stream()
                .map(integrante -> integrante.getMinisteriado().getPessoa().getId())
                .toList();
        Set<Long> ocupadasEmOutroMinisterio = outrosMinisterios.pessoasComConflito(
                escala.getMinisterioId(), pessoaIds, escala.getInicio(), escala.getFim());

        List<Aviso> avisos = AvisosDaEscala.calcular(escala, conflitos, ocupadasEmOutroMinisterio, relogio.getZone());
        return new EscalaDetalhe(escala, avisos, escala.realizada(agora));
    }

    private static List<Long> ministeriadoIds(Escala escala) {
        return escala.getIntegrantes().stream()
                .map(EscalaIntegrante::getMinisteriado)
                .map(Ministeriado::getId)
                .toList();
    }

    /**
     * Busca as funções pedidas no ministério da requisição. Uma de outro ministério não é
     * encontrada e recebe a mesma resposta de uma que não existe (409). Se a função é do
     * ministeriado e está ativa, quem confere é a {@link Escala}.
     */
    private List<Funcao> funcoesDoMinisterio(List<Long> ids) {
        Map<Long, Funcao> porId = funcoes.findAllById(ids).stream()
                .collect(Collectors.toMap(Funcao::getId, Function.identity()));
        List<Funcao> encontradas = new ArrayList<>();
        for (Long id : ids) {
            Funcao funcao = porId.get(id);
            if (funcao == null) {
                throw new RegraNegocioException("Função " + id + " não encontrada.");
            }
            encontradas.add(funcao);
        }
        return encontradas;
    }

    /** As músicas pedidas, com os tons por vocalista carregados. Música de outro ministério: 409. */
    private Map<Long, Musica> musicasDoMinisterio(List<MusicaSolicitada> solicitadas) {
        Set<Long> ids = idsSemRepetir(solicitadas.stream().map(MusicaSolicitada::musicaId).toList());
        Map<Long, Musica> porId = musicas.findAllById(ids).stream()
                .collect(Collectors.toMap(Musica::getId, Function.identity()));
        for (Long id : ids) {
            if (!porId.containsKey(id)) {
                throw new RegraNegocioException("Música " + id + " não encontrada.");
            }
        }
        if (!ids.isEmpty()) {
            musicas.carregarTons(ids);
        }
        return porId;
    }

    /** Os momentos pedidos (os que vieram preenchidos). Momento de outro ministério: 409. */
    private Map<Long, MomentoLiturgico> momentosDoMinisterio(List<MusicaSolicitada> solicitadas) {
        Set<Long> ids = idsSemRepetir(solicitadas.stream()
                .map(MusicaSolicitada::momentoId)
                .filter(Objects::nonNull)
                .toList());
        Map<Long, MomentoLiturgico> porId = momentos.findAllById(ids).stream()
                .collect(Collectors.toMap(MomentoLiturgico::getId, Function.identity()));
        for (Long id : ids) {
            if (!porId.containsKey(id)) {
                throw new RegraNegocioException("Momento " + id + " não encontrado.");
            }
        }
        return porId;
    }

    private static Set<Long> idsSemRepetir(Collection<Long> ids) {
        return new LinkedHashSet<>(ids);
    }

    private OffsetDateTime inicioDoDia(LocalDate dia) {
        return dia.atStartOfDay(relogio.getZone()).toOffsetDateTime();
    }

    private OffsetDateTime agora() {
        return OffsetDateTime.now(relogio);
    }
}
