package com.mathdev.ministryhub.ministerio.application;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.ministerio.domain.Ministerio;
import com.mathdev.ministryhub.ministerio.domain.MinisterioCriado;
import com.mathdev.ministryhub.ministerio.domain.StatusMinisterio;
import com.mathdev.ministryhub.ministerio.infra.MinisterioRepository;
import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;

/**
 * Casos de uso do ministério. Não há exclusão nem listagem de todos: o ministério só é
 * inativado, e a listagem espera o login (um ministério não deve ver a lista dos outros).
 */
@Service
public class MinisterioService {

    private final MinisterioRepository repositorio;
    private final ApplicationEventPublisher eventos;

    public MinisterioService(MinisterioRepository repositorio, ApplicationEventPublisher eventos) {
        this.repositorio = repositorio;
        this.eventos = eventos;
    }

    /**
     * Cria o ministério e publica {@link MinisterioCriado} na mesma transação. O {@code save}
     * já executa o {@code insert} (id gerado pelo banco), então o evento sai com o id preenchido.
     */
    @Transactional
    public Ministerio criar(String nome) {
        Ministerio ministerio = repositorio.save(Ministerio.criar(nome));
        eventos.publishEvent(new MinisterioCriado(ministerio.getId()));
        return ministerio;
    }

    @Transactional(readOnly = true)
    public Ministerio buscar(Long id) {
        return repositorio.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Ministério não encontrado."));
    }

    /** As alterações na entidade gerenciada são gravadas no fim da transação, sem {@code save}. */
    @Transactional
    public Ministerio renomear(Long id, String nome) {
        Ministerio ministerio = buscar(id);
        ministerio.renomear(nome);
        return ministerio;
    }

    @Transactional
    public Ministerio alterarStatus(Long id, StatusMinisterio status) {
        Ministerio ministerio = buscar(id);
        switch (status) {
            case ATIVO -> ministerio.ativar();
            case INATIVO -> ministerio.inativar();
        }
        return ministerio;
    }
}
