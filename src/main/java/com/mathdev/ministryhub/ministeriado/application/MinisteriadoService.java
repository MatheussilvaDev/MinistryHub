package com.mathdev.ministryhub.ministeriado.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.funcao.infra.FuncaoRepository;
import com.mathdev.ministryhub.ministeriado.application.DadosMinisteriado.FuncaoSolicitada;
import com.mathdev.ministryhub.ministeriado.domain.FuncaoAtribuida;
import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.ministeriado.domain.MinisteriadoSeraExcluido;
import com.mathdev.ministryhub.ministeriado.domain.Pessoa;
import com.mathdev.ministryhub.ministeriado.domain.StatusMinisteriado;
import com.mathdev.ministryhub.ministeriado.domain.TipoMinisteriado;
import com.mathdev.ministryhub.ministeriado.infra.MinisteriadoEspecificacoes;
import com.mathdev.ministryhub.ministeriado.infra.MinisteriadoRepository;
import com.mathdev.ministryhub.ministeriado.infra.PessoaRepository;
import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

/**
 * Casos de uso do ministeriado, sempre dentro do ministério da requisição: os repositórios de
 * {@code Ministeriado} e {@code Funcao} já filtram pelo {@code @TenantId}, então um ministeriado
 * ou uma função de outro ministério simplesmente não é encontrado.
 *
 * <p>A {@link Pessoa} é global e é reaproveitada entre ministérios pelo e-mail. Nenhum retorno
 * daqui diz em quais outros ministérios ela está.
 *
 * <p>Ordem nos métodos que alteram: primeiro todas as consultas e checagens, depois as
 * alterações nas entidades. O Hibernate grava as alterações pendentes antes de cada consulta
 * (flush automático); na ordem inversa, um dado inválido iria ao banco antes de ser recusado.
 */
@Service
public class MinisteriadoService {

    static final String NAO_ENCONTRADO = "Ministeriado não encontrado.";
    static final String JA_E_MINISTERIADO = "Esta pessoa já é ministeriado deste ministério.";
    static final String DADOS_COMPARTILHADOS = "Os dados pessoais desta pessoa são compartilhados "
            + "com outro ministério e não podem ser alterados aqui.";
    static final String EMAIL_DE_OUTRA_PESSOA = "Este e-mail já pertence a outra pessoa.";
    static final String EM_ESCALA = "Ministeriado vinculado a uma escala não pode ser excluído. Inative-o.";

    /** Por nome; o id desempata homônimos, para a ordem não mudar entre uma página e outra. */
    private static final Sort ORDEM = Sort.by("pessoa.nome", "id");

    private final MinisteriadoRepository repositorio;
    private final PessoaRepository pessoas;
    private final FuncaoRepository funcoes;
    private final VinculoEscalaVerificador escalas;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    public MinisteriadoService(
            MinisteriadoRepository repositorio,
            PessoaRepository pessoas,
            FuncaoRepository funcoes,
            VinculoEscalaVerificador escalas,
            ApplicationEventPublisher eventos,
            Clock relogio) {
        this.repositorio = repositorio;
        this.pessoas = pessoas;
        this.funcoes = funcoes;
        this.escalas = escalas;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    /**
     * Uma página de ministeriados, por nome, em três consultas fixas (mais a contagem do total),
     * qualquer que seja o tamanho da página: a página com as pessoas, as funções dos que vieram
     * nela, e quais deles estão em escala.
     */
    @Transactional(readOnly = true)
    public Page<MinisteriadoDetalhe> listar(
            @Nullable Long funcaoId,
            @Nullable StatusMinisteriado status,
            @Nullable TipoMinisteriado tipo,
            @Nullable String nome,
            int pagina,
            int tamanho) {

        Page<Ministeriado> encontrados = repositorio.findAll(
                MinisteriadoEspecificacoes.filtradoPor(funcaoId, status, tipo, nome),
                PageRequest.of(pagina, tamanho, ORDEM));

        List<Long> ids = encontrados.map(Ministeriado::getId).getContent();
        if (ids.isEmpty()) {
            return encontrados.map(ministeriado -> new MinisteriadoDetalhe(ministeriado, true));
        }
        repositorio.carregarFuncoes(ids);
        Set<Long> emEscala = escalas.comEscala(ids);
        return encontrados.map(ministeriado ->
                new MinisteriadoDetalhe(ministeriado, !emEscala.contains(ministeriado.getId())));
    }

    @Transactional(readOnly = true)
    public MinisteriadoDetalhe buscar(Long id) {
        return detalhe(buscarCompleto(id));
    }

    /**
     * Cadastra o ministeriado, reaproveitando a {@link Pessoa} se o e-mail já existir. Nesse
     * caso vale o nome já gravado, e o nome enviado é ignorado.
     */
    @Transactional
    public MinisteriadoDetalhe criar(DadosMinisteriado dados) {
        List<FuncaoAtribuida> funcoesAtribuidas = funcoesDoMinisterio(dados.funcoes());
        Pessoa pessoa = pessoaComEmail(dados.nome(), dados.email());
        if (repositorio.existsByPessoaId(pessoa.getId())) {
            throw new RegraNegocioException(JA_E_MINISTERIADO);
        }

        LocalDate dataEntrada = dados.dataEntrada() != null ? dados.dataEntrada() : LocalDate.now(relogio);
        Ministeriado ministeriado = Ministeriado.criar(pessoa, dataEntrada, dados.observacoes(), funcoesAtribuidas);
        return detalhe(repositorio.save(ministeriado));
    }

    /**
     * Edita o ministeriado e, se mudarem, o nome e o e-mail da pessoa. A lista de funções é
     * substituída pela enviada. Sem {@code dataEntrada}, mantém a atual; sem observações, apaga.
     *
     * <p>Os dados da pessoa só mudam se ela for ministeriado só deste ministério: senão a
     * alteração apareceria nos outros. Com o login, só a própria pessoa vai editar esses dados.
     */
    @Transactional
    public MinisteriadoDetalhe alterar(Long id, DadosMinisteriado dados) {
        Ministeriado ministeriado = buscarCompleto(id);
        Pessoa pessoa = ministeriado.getPessoa();
        List<FuncaoAtribuida> funcoesAtribuidas = funcoesDoMinisterio(dados.funcoes());

        if (pessoa.dadosDiferentesDe(dados.nome(), dados.email())) {
            if (pessoas.contarMinisteriados(pessoa.getId()) > 1) {
                throw new RegraNegocioException(DADOS_COMPARTILHADOS);
            }
            if (pessoas.existsByEmailAndIdNot(Pessoa.normalizarEmail(dados.email()), pessoa.getId())) {
                throw new RegraNegocioException(EMAIL_DE_OUTRA_PESSOA);
            }
        }

        ministeriado.substituirFuncoes(funcoesAtribuidas);
        pessoa.alterarDados(dados.nome(), dados.email());
        LocalDate dataEntrada = dados.dataEntrada() != null ? dados.dataEntrada() : ministeriado.getDataEntrada();
        ministeriado.alterarDados(dataEntrada, dados.observacoes());
        return detalhe(ministeriado);
    }

    /** Reativar mantém as funções que o ministeriado tinha. */
    @Transactional
    public MinisteriadoDetalhe alterarStatus(Long id, StatusMinisteriado status) {
        Ministeriado ministeriado = buscarCompleto(id);
        switch (status) {
            case ATIVO -> ministeriado.ativar();
            case INATIVO -> ministeriado.inativar();
        }
        return detalhe(ministeriado);
    }

    /**
     * Exclui o ministeriado e as funções dele. A pessoa só é apagada se não for ministeriado de
     * mais nenhum ministério (LGPD: não guardar dados de quem não tem mais vínculo).
     *
     * <p>Antes, o evento {@link MinisteriadoSeraExcluido} deixa os outros módulos removerem o que
     * depende do ministeriado (os tons por vocalista, no repertório), na mesma transação.
     *
     * <p>O primeiro {@code flush} executa o {@code delete} do ministeriado antes da contagem, para
     * que ela não o conte mais. O segundo faz uma violação de FK sair daqui como
     * {@code DataIntegrityViolationException} (409), e não no commit.
     */
    @Transactional
    public void excluir(Long id) {
        Ministeriado ministeriado = buscarCompleto(id);
        if (!escalas.comEscala(List.of(id)).isEmpty()) {
            throw new RegraNegocioException(EM_ESCALA);
        }

        eventos.publishEvent(new MinisteriadoSeraExcluido(id));
        Pessoa pessoa = ministeriado.getPessoa();
        repositorio.delete(ministeriado);
        repositorio.flush();
        if (pessoas.contarMinisteriados(pessoa.getId()) == 0) {
            pessoas.delete(pessoa);
            pessoas.flush();
        }
    }

    private Ministeriado buscarCompleto(Long id) {
        return repositorio.buscarCompleto(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(NAO_ENCONTRADO));
    }

    private MinisteriadoDetalhe detalhe(Ministeriado ministeriado) {
        boolean podeExcluir = escalas.comEscala(List.of(ministeriado.getId())).isEmpty();
        return new MinisteriadoDetalhe(ministeriado, podeExcluir);
    }

    /**
     * A pessoa com o e-mail, ou uma nova. {@link Pessoa#criar} valida e normaliza nome e e-mail
     * antes da busca. Se outra transação estiver gravando o mesmo e-mail agora,
     * {@code inserirSeNaoExistir} espera por ela e a busca seguinte encontra a pessoa gravada.
     */
    private Pessoa pessoaComEmail(String nome, String email) {
        Pessoa dados = Pessoa.criar(nome, email);
        return pessoas.findByEmail(dados.getEmail()).orElseGet(() -> {
            pessoas.inserirSeNaoExistir(dados.getNome(), dados.getEmail());
            return pessoas.findByEmail(dados.getEmail()).orElseThrow();
        });
    }

    /**
     * Busca as funções pedidas no ministério da requisição. Uma função de outro ministério não é
     * encontrada, e recebe a mesma resposta de uma que não existe: 409, porque o problema está no
     * conteúdo do corpo, e não na rota. Se a função está ativa, quem confere é o {@link Ministeriado}.
     */
    private List<FuncaoAtribuida> funcoesDoMinisterio(List<FuncaoSolicitada> solicitadas) {
        List<Long> ids = solicitadas.stream().map(FuncaoSolicitada::funcaoId).toList();
        Map<Long, Funcao> porId = funcoes.findAllById(ids).stream()
                .collect(Collectors.toMap(Funcao::getId, Function.identity()));

        List<FuncaoAtribuida> atribuidas = new ArrayList<>();
        for (FuncaoSolicitada solicitada : solicitadas) {
            Funcao funcao = porId.get(solicitada.funcaoId());
            if (funcao == null) {
                throw new RegraNegocioException("Função " + solicitada.funcaoId() + " não encontrada.");
            }
            atribuidas.add(new FuncaoAtribuida(funcao, solicitada.tipo()));
        }
        return atribuidas;
    }
}
