package com.mathdev.ministryhub.repertorio.application;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.repertorio.domain.Tema;
import com.mathdev.ministryhub.repertorio.infra.TemaRepository;
import com.mathdev.ministryhub.repertorio.infra.MusicaRepository;
import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

/**
 * Casos de uso do tema, no mesmo formato do {@code FuncaoService}: sempre dentro
 * do ministério da requisição, então um tema de outro ministério não é encontrado (404).
 */
@Service
public class TemaService {

    static final String NAO_ENCONTRADO = "Tema não encontrado.";
    static final String NOME_DUPLICADO = "Já existe um tema com este nome.";
    static final String MOMENTO_EM_USO = "Tema em uso. Desative-o em vez de excluir.";

    private final TemaRepository repositorio;
    private final MusicaRepository musicas;
    private final TemaUsoVerificador escalas;

    public TemaService(
            TemaRepository repositorio, MusicaRepository musicas, TemaUsoVerificador escalas) {
        this.repositorio = repositorio;
        this.musicas = musicas;
        this.escalas = escalas;
    }

    /** Todos os temas, ou só os ativos ou só os desativados, pela ordem e depois pelo nome. */
    @Transactional(readOnly = true)
    public List<Tema> listar(@Nullable Boolean ativo) {
        if (ativo == null) {
            return repositorio.findAllByOrderByOrdemAscNomeAsc();
        }
        return repositorio.findByAtivoOrderByOrdemAscNomeAsc(ativo);
    }

    @Transactional(readOnly = true)
    public Tema buscar(Long id) {
        return repositorio.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException(NAO_ENCONTRADO));
    }

    /** A entidade é criada antes da checagem para que a comparação use o nome já limpo. */
    @Transactional
    public Tema criar(String nome, int ordem) {
        Tema tema = Tema.criar(nome, ordem);
        if (repositorio.existeComNome(tema.getNome())) {
            throw new RegraNegocioException(NOME_DUPLICADO);
        }
        return repositorio.save(tema);
    }

    /**
     * A duplicidade é conferida antes de mexer na entidade, pelo mesmo motivo explicado em
     * {@code FuncaoService.alterar} (flush automático antes da consulta).
     */
    @Transactional
    public Tema alterar(Long id, String nome, int ordem) {
        Tema tema = buscar(id);
        if (repositorio.existeOutroComNome(nome.strip(), id)) {
            throw new RegraNegocioException(NOME_DUPLICADO);
        }
        tema.alterar(nome, ordem);
        return tema;
    }

    @Transactional
    public Tema alterarStatus(Long id, boolean ativo) {
        Tema tema = buscar(id);
        if (ativo) {
            tema.ativar();
        } else {
            tema.desativar();
        }
        return tema;
    }

    /**
     * Tema usado por alguma música ou numa escala não é excluído: o cliente deve desativá-lo.
     * As FKs de {@code musica_tema} e {@code escala_musica} são a rede de segurança; o
     * {@code flush} faz uma violação delas sair daqui como {@code DataIntegrityViolationException} (409).
     */
    @Transactional
    public void excluir(Long id) {
        Tema tema = buscar(id);
        if (musicas.existeComTema(id) || escalas.emEscala(id)) {
            throw new RegraNegocioException(MOMENTO_EM_USO);
        }
        repositorio.delete(tema);
        repositorio.flush();
    }
}
