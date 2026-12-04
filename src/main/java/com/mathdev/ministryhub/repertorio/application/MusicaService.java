package com.mathdev.ministryhub.repertorio.application;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.ministeriado.infra.MinisteriadoRepository;
import com.mathdev.ministryhub.repertorio.domain.DadosMusica;
import com.mathdev.ministryhub.repertorio.domain.MomentoLiturgico;
import com.mathdev.ministryhub.repertorio.domain.Musica;
import com.mathdev.ministryhub.repertorio.domain.Tom;
import com.mathdev.ministryhub.repertorio.infra.MomentoLiturgicoRepository;
import com.mathdev.ministryhub.repertorio.infra.MusicaEspecificacoes;
import com.mathdev.ministryhub.repertorio.infra.MusicaRepository;
import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

/**
 * Casos de uso do repertório, sempre dentro do ministério da requisição: música, momento e
 * ministeriado de outro ministério simplesmente não são encontrados.
 *
 * <p>Como no {@code MinisteriadoService}, nos métodos que alteram vêm primeiro as consultas e
 * checagens e depois as alterações nas entidades, por causa do flush automático do Hibernate.
 */
@Service
public class MusicaService {

    static final String NAO_ENCONTRADA = "Música não encontrada.";
    static final String DUPLICADA = "Esta música já está no repertório.";
    static final String EM_ESCALA = "Música usada em escala não pode ser excluída. Desative-a.";
    static final String MINISTERIADO_NAO_ENCONTRADO = "Ministeriado não encontrado.";
    static final String SEM_TOM = "Este ministeriado não tem tom nesta música.";

    /** Por título; o id desempata títulos iguais (de artistas diferentes) entre as páginas. */
    private static final Sort ORDEM = Sort.by("titulo", "id");

    private final MusicaRepository repositorio;
    private final MomentoLiturgicoRepository momentos;
    private final MinisteriadoRepository ministeriados;
    private final MusicaUsoVerificador uso;

    public MusicaService(
            MusicaRepository repositorio,
            MomentoLiturgicoRepository momentos,
            MinisteriadoRepository ministeriados,
            MusicaUsoVerificador uso) {
        this.repositorio = repositorio;
        this.momentos = momentos;
        this.ministeriados = ministeriados;
        this.uso = uso;
    }

    /**
     * Uma página de músicas, por título, em quatro consultas fixas (mais a contagem do total):
     * a página, os momentos, os tons com os vocalistas, e quais estão em escala.
     */
    @Transactional(readOnly = true)
    public Page<MusicaDetalhe> listar(
            @Nullable String busca, @Nullable Long momentoId, boolean ativa, int pagina, int tamanho) {

        Page<Musica> encontradas = repositorio.findAll(
                MusicaEspecificacoes.filtradoPor(busca, momentoId, ativa),
                PageRequest.of(pagina, tamanho, ORDEM));

        List<Long> ids = encontradas.map(Musica::getId).getContent();
        if (ids.isEmpty()) {
            return encontradas.map(musica -> new MusicaDetalhe(musica, true));
        }
        repositorio.carregarMomentos(ids);
        repositorio.carregarTons(ids);
        Set<Long> emEscala = uso.emEscala(ids);
        return encontradas.map(musica -> new MusicaDetalhe(musica, !emEscala.contains(musica.getId())));
    }

    @Transactional(readOnly = true)
    public MusicaDetalhe buscar(Long id) {
        return detalhe(buscarCompleta(id));
    }

    /** A entidade é criada antes da checagem para que a comparação use título e artista já limpos. */
    @Transactional
    public MusicaDetalhe criar(DadosMusica dados, Collection<Long> momentoIds) {
        Musica musica = Musica.criar(dados, momentosDoMinisterio(momentoIds));
        if (repositorio.existeComTituloEArtista(musica.getTitulo(), paraComparar(musica.getArtista()))) {
            throw new RegraNegocioException(DUPLICADA);
        }
        return detalhe(repositorio.save(musica));
    }

    /**
     * Troca os dados e a lista inteira de momentos. Manter o próprio título e artista (mesmo
     * trocando maiúsculas ou acentos) não conta como duplicidade.
     */
    @Transactional
    public MusicaDetalhe alterar(Long id, DadosMusica dados, Collection<Long> momentoIds) {
        Musica musica = buscarCompleta(id);
        List<MomentoLiturgico> novosMomentos = momentosDoMinisterio(momentoIds);
        if (repositorio.existeOutraComTituloEArtista(
                dados.titulo().strip(), paraComparar(dados.artista()), id)) {
            throw new RegraNegocioException(DUPLICADA);
        }
        musica.alterar(dados, novosMomentos);
        return detalhe(musica);
    }

    @Transactional
    public MusicaDetalhe alterarStatus(Long id, boolean ativa) {
        Musica musica = buscarCompleta(id);
        if (ativa) {
            musica.ativar();
        } else {
            musica.desativar();
        }
        return detalhe(musica);
    }

    /**
     * Música usada em escala não é excluída: o cliente deve desativá-la. Os tons por vocalista
     * e os vínculos com momentos saem junto. O {@code flush} faz uma violação de FK sair daqui
     * como {@code DataIntegrityViolationException} (409), e não no commit.
     */
    @Transactional
    public void excluir(Long id) {
        Musica musica = buscarCompleta(id);
        if (!uso.emEscala(List.of(id)).isEmpty()) {
            throw new RegraNegocioException(EM_ESCALA);
        }
        repositorio.delete(musica);
        repositorio.flush();
    }

    /**
     * Cria ou troca o tom do vocalista na música. O ministeriado vem da rota, então um que não
     * existe no ministério dá 404; se ele pode ter tom (ativo, com função de voz), quem confere
     * é a {@link Musica}.
     */
    @Transactional
    public MusicaDetalhe definirTom(Long id, Long ministeriadoId, Tom tom) {
        Musica musica = buscarCompleta(id);
        Ministeriado vocalista = ministeriados.buscarCompleto(ministeriadoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(MINISTERIADO_NAO_ENCONTRADO));
        musica.definirTom(vocalista, tom);
        return detalhe(musica);
    }

    @Transactional
    public void removerTom(Long id, Long ministeriadoId) {
        Musica musica = buscarCompleta(id);
        if (!musica.removerTom(ministeriadoId)) {
            throw new RecursoNaoEncontradoException(SEM_TOM);
        }
    }

    /** A música com os momentos e os tons, em duas consultas (uma por coleção), como na listagem. */
    private Musica buscarCompleta(Long id) {
        Musica musica = repositorio.buscarComMomentos(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(NAO_ENCONTRADA));
        repositorio.carregarTons(List.of(id));
        return musica;
    }

    private MusicaDetalhe detalhe(Musica musica) {
        boolean podeExcluir = uso.emEscala(List.of(musica.getId())).isEmpty();
        return new MusicaDetalhe(musica, podeExcluir);
    }

    /**
     * Busca os momentos pedidos no ministério da requisição, sem repetir. Um momento de outro
     * ministério não é encontrado e recebe a mesma resposta de um que não existe: 409, porque o
     * problema está no corpo, e não na rota (como as funções do ministeriado). Se o momento está
     * ativo, quem confere é a {@link Musica}.
     */
    private List<MomentoLiturgico> momentosDoMinisterio(Collection<Long> momentoIds) {
        Set<Long> ids = new LinkedHashSet<>(momentoIds);
        Map<Long, MomentoLiturgico> porId = momentos.findAllById(ids).stream()
                .collect(Collectors.toMap(MomentoLiturgico::getId, Function.identity()));

        List<MomentoLiturgico> encontrados = new ArrayList<>();
        for (Long momentoId : ids) {
            MomentoLiturgico momento = porId.get(momentoId);
            if (momento == null) {
                throw new RegraNegocioException("Momento " + momentoId + " não encontrado.");
            }
            encontrados.add(momento);
        }
        return encontrados;
    }

    /** Como o índice único compara: sem espaços nas pontas, e sem artista igual a {@code ""}. */
    private static String paraComparar(@Nullable String artista) {
        return artista == null ? "" : artista.strip();
    }
}
