package com.mathdev.ministryhub.ministeriado.infra;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.mathdev.ministryhub.ministeriado.domain.Pessoa;

/**
 * {@link Pessoa} é global, então estas consultas não passam pelo filtro de ministério. Os
 * e-mails recebidos aqui já vêm normalizados ({@link Pessoa#normalizarEmail}).
 */
public interface PessoaRepository extends JpaRepository<Pessoa, Long> {

    Optional<Pessoa> findByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Long id);

    /**
     * Insere a pessoa, ou não faz nada se o e-mail já existir. É a defesa contra dois
     * cadastros simultâneos do mesmo e-mail novo, em ministérios diferentes.
     *
     * <p>Com um {@code insert} comum, a segunda transação esbarraria no índice único, e uma
     * transação do PostgreSQL que falha não pode continuar. Com {@code on conflict do nothing},
     * o PostgreSQL faz a segunda esperar a primeira terminar e, se ela gravou, simplesmente não
     * insere. Uma consulta depois disso já enxerga a pessoa gravada pela outra transação
     * (no nível {@code read committed}, cada comando vê o que já foi confirmado).
     *
     * <p>SQL nativo porque o JPA não tem {@code on conflict}. As datas de auditoria saem do
     * {@code now()} do banco, em vez do {@code EntidadeAuditavel}.
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into pessoa (nome, email, criado_em, atualizado_em)
            values (:nome, :email, now(), now())
            on conflict (email) do nothing
            """)
    void inserirSeNaoExistir(String nome, String email);

    /**
     * Em quantos ministérios a pessoa é ministeriado, <b>somando todos os ministérios</b>.
     *
     * <p>Atravessa ministérios de propósito, como a {@code ConflitoHorarioEntreMinisteriosConsulta}
     * da escala, e por isso é SQL nativo: uma consulta JPA em {@code Ministeriado} seria filtrada
     * pelo ministério da requisição e contaria só ele. Devolve apenas um número, nunca quais são os outros ministérios.
     * Usada para decidir se os dados da pessoa podem ser editados e se ela deve ser apagada
     * (ver ADR 0002).
     */
    @Query(nativeQuery = true, value = "select count(*) from ministeriado where pessoa_id = :pessoaId")
    long contarMinisteriados(Long pessoaId);
}
