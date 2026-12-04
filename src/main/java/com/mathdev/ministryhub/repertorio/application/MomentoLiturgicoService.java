package com.mathdev.ministryhub.repertorio.application;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.repertorio.domain.MomentoLiturgico;
import com.mathdev.ministryhub.repertorio.infra.MomentoLiturgicoRepository;
import com.mathdev.ministryhub.repertorio.infra.MusicaRepository;
import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

/**
 * Casos de uso do momento litúrgico, no mesmo formato do {@code FuncaoService}: sempre dentro
 * do ministério da requisição, então um momento de outro ministério não é encontrado (404).
 */
@Service
public class MomentoLiturgicoService {

    static final String NAO_ENCONTRADO = "Momento litúrgico não encontrado.";
    static final String NOME_DUPLICADO = "Já existe um momento litúrgico com este nome.";
    static final String MOMENTO_EM_USO = "Momento em uso. Desative-o em vez de excluir.";

    private final MomentoLiturgicoRepository repositorio;
    private final MusicaRepository musicas;
    private final MomentoUsoVerificador escalas;

    public MomentoLiturgicoService(
            MomentoLiturgicoRepository repositorio, MusicaRepository musicas, MomentoUsoVerificador escalas) {
        this.repositorio = repositorio;
        this.musicas = musicas;
        this.escalas = escalas;
    }

    /** Todos os momentos, ou só os ativos ou só os desativados, pela ordem e depois pelo nome. */
    @Transactional(readOnly = true)
    public List<MomentoLiturgico> listar(@Nullable Boolean ativo) {
        if (ativo == null) {
            return repositorio.findAllByOrderByOrdemAscNomeAsc();
        }
        return repositorio.findByAtivoOrderByOrdemAscNomeAsc(ativo);
    }

    @Transactional(readOnly = true)
    public MomentoLiturgico buscar(Long id) {
        return repositorio.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException(NAO_ENCONTRADO));
    }

    /** A entidade é criada antes da checagem para que a comparação use o nome já limpo. */
    @Transactional
    public MomentoLiturgico criar(String nome, int ordem) {
        MomentoLiturgico momento = MomentoLiturgico.criar(nome, ordem);
        if (repositorio.existeComNome(momento.getNome())) {
            throw new RegraNegocioException(NOME_DUPLICADO);
        }
        return repositorio.save(momento);
    }

    /**
     * A duplicidade é conferida antes de mexer na entidade, pelo mesmo motivo explicado em
     * {@code FuncaoService.alterar} (flush automático antes da consulta).
     */
    @Transactional
    public MomentoLiturgico alterar(Long id, String nome, int ordem) {
        MomentoLiturgico momento = buscar(id);
        if (repositorio.existeOutroComNome(nome.strip(), id)) {
            throw new RegraNegocioException(NOME_DUPLICADO);
        }
        momento.alterar(nome, ordem);
        return momento;
    }

    @Transactional
    public MomentoLiturgico alterarStatus(Long id, boolean ativo) {
        MomentoLiturgico momento = buscar(id);
        if (ativo) {
            momento.ativar();
        } else {
            momento.desativar();
        }
        return momento;
    }

    /**
     * Momento usado por alguma música ou numa escala não é excluído: o cliente deve desativá-lo.
     * As FKs de {@code musica_momento} e {@code escala_musica} são a rede de segurança; o
     * {@code flush} faz uma violação delas sair daqui como {@code DataIntegrityViolationException} (409).
     */
    @Transactional
    public void excluir(Long id) {
        MomentoLiturgico momento = buscar(id);
        if (musicas.existeComMomento(id) || escalas.emEscala(id)) {
            throw new RegraNegocioException(MOMENTO_EM_USO);
        }
        repositorio.delete(momento);
        repositorio.flush();
    }
}
