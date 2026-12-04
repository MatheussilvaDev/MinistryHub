package com.mathdev.ministryhub.funcao.application;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.funcao.domain.TipoFuncao;
import com.mathdev.ministryhub.funcao.infra.FuncaoRepository;
import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

/**
 * Casos de uso da função, sempre dentro do ministério da requisição: o repositório já filtra
 * pelo {@code @TenantId}, então uma função de outro ministério simplesmente não é encontrada (404).
 */
@Service
public class FuncaoService {

    static final String NOME_DUPLICADO = "Já existe uma função com este nome.";
    static final String FUNCAO_EM_USO = "Função em uso. Desative-a em vez de excluir.";

    private final FuncaoRepository repositorio;
    private final FuncaoUsoVerificador usoVerificador;

    public FuncaoService(FuncaoRepository repositorio, FuncaoUsoVerificador usoVerificador) {
        this.repositorio = repositorio;
        this.usoVerificador = usoVerificador;
    }

    /** Todas as funções do ministério, ou só as ativas ou só as inativas, ordenadas por nome. */
    @Transactional(readOnly = true)
    public List<Funcao> listar(@Nullable Boolean ativa) {
        if (ativa == null) {
            return repositorio.findAllByOrderByNomeAsc();
        }
        return repositorio.findByAtivaOrderByNomeAsc(ativa);
    }

    @Transactional(readOnly = true)
    public Funcao buscar(Long id) {
        return repositorio.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Função não encontrada."));
    }

    /**
     * A entidade é criada antes da checagem de duplicidade para que a comparação use o nome
     * já limpo (sem espaços nas pontas), o mesmo que vai para o banco.
     */
    @Transactional
    public Funcao criar(String nome, TipoFuncao tipo) {
        Funcao funcao = Funcao.criar(nome, tipo);
        if (repositorio.existeComNome(funcao.getNome())) {
            throw new RegraNegocioException(NOME_DUPLICADO);
        }
        return repositorio.save(funcao);
    }

    /**
     * Manter o próprio nome (mesmo trocando maiúsculas) não conta como duplicidade.
     *
     * <p>A duplicidade é conferida <b>antes</b> de mexer na entidade: ela já está gerenciada, e o
     * Hibernate grava as alterações pendentes antes de rodar uma consulta (flush automático).
     * Na ordem inversa, o {@code update} com o nome repetido iria ao banco antes da checagem e
     * esbarraria no índice único. Por isso o {@code strip} aqui, o mesmo que a entidade faz.
     */
    @Transactional
    public Funcao alterar(Long id, String nome, TipoFuncao tipo) {
        Funcao funcao = buscar(id);
        if (repositorio.existeOutraComNome(nome.strip(), id)) {
            throw new RegraNegocioException(NOME_DUPLICADO);
        }
        funcao.alterar(nome, tipo);
        return funcao;
    }

    @Transactional
    public Funcao alterarStatus(Long id, boolean ativa) {
        Funcao funcao = buscar(id);
        if (ativa) {
            funcao.ativar();
        } else {
            funcao.desativar();
        }
        return funcao;
    }

    /**
     * Função em uso não é excluída: o cliente deve desativá-la. A consulta ao verificador é a
     * regra; a FK {@code ON DELETE RESTRICT} das tabelas que apontam para {@code funcao} é a rede
     * de segurança (vira 409 no {@code GlobalExceptionHandler}).
     *
     * <p>O {@code flush} executa o {@code delete} aqui, e não no commit, para que uma violação
     * de FK saia deste método como {@code DataIntegrityViolationException}.
     */
    @Transactional
    public void excluir(Long id) {
        Funcao funcao = buscar(id);
        if (usoVerificador.emUso(id)) {
            throw new RegraNegocioException(FUNCAO_EM_USO);
        }
        repositorio.delete(funcao);
        repositorio.flush();
    }
}
