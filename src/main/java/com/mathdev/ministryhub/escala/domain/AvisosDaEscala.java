package com.mathdev.ministryhub.escala.domain;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mathdev.ministryhub.funcao.domain.Funcao;
import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.ministeriado.domain.TipoMinisteriado;

/**
 * Calcula os avisos da escala. É uma função pura: o que vem do banco (os conflitos de horário)
 * chega pronto do serviço, e o resto sai da própria escala. Assim as regras são testadas sem
 * banco.
 *
 * <p>Ordem dos avisos: por tipo (a ordem de {@link TipoAviso}, menos as funções, que vêm por
 * nome) e, dentro do tipo, pelo nome do integrante. Escala cancelada não tem avisos.
 */
public final class AvisosDaEscala {

    static final String OUTRO_MINISTERIO = "Esta pessoa já está escalada em outro compromisso neste horário.";

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");

    private AvisosDaEscala() {
    }

    /**
     * @param conflitos escalas deste ministério que se sobrepõem a esta, por ministeriado
     * @param pessoasComConflitoEmOutroMinisterio ids das pessoas (não dos ministeriados) que estão
     *        numa escala de outro ministério no mesmo horário
     * @param fuso em que as datas aparecem nas mensagens
     */
    public static List<Aviso> calcular(
            Escala escala, List<ConflitoHorario> conflitos, Set<Long> pessoasComConflitoEmOutroMinisterio, ZoneId fuso) {

        if (escala.isCancelada()) {
            return List.of();
        }
        List<EscalaIntegrante> integrantes = escala.getIntegrantes().stream()
                .sorted(Comparator.comparing((EscalaIntegrante integrante) -> nome(integrante.getMinisteriado())))
                .toList();

        List<Aviso> avisos = new ArrayList<>();
        for (EscalaIntegrante integrante : integrantes) {
            Ministeriado ministeriado = integrante.getMinisteriado();
            if (!ministeriado.isAtivo()) {
                avisos.add(new Aviso(TipoAviso.MINISTERIADO_INATIVO,
                        nome(ministeriado) + " está inativo no ministério.", ministeriado.getId(), null, null));
            }
        }
        for (EscalaIntegrante integrante : integrantes) {
            Ministeriado ministeriado = integrante.getMinisteriado();
            conflitos.stream()
                    .filter(conflito -> conflito.ministeriadoId().equals(ministeriado.getId()))
                    .sorted(Comparator.comparing(ConflitoHorario::inicio))
                    .forEach(conflito -> avisos.add(new Aviso(TipoAviso.CONFLITO_HORARIO,
                            nome(ministeriado) + " também está na escala \"" + conflito.titulo() + "\" de "
                                    + DATA_HORA.format(conflito.inicio().atZoneSameInstant(fuso)) + ".",
                            ministeriado.getId(), null, conflito.escalaId())));
        }
        for (EscalaIntegrante integrante : integrantes) {
            Ministeriado ministeriado = integrante.getMinisteriado();
            if (pessoasComConflitoEmOutroMinisterio.contains(ministeriado.getPessoa().getId())) {
                avisos.add(new Aviso(TipoAviso.CONFLITO_HORARIO_OUTRO_MINISTERIO,
                        OUTRO_MINISTERIO, ministeriado.getId(), null, null));
            }
        }
        avisos.addAll(funcoesSoComPreparacao(integrantes));
        for (EscalaIntegrante integrante : integrantes) {
            if (integrante.getConfirmacao() == Confirmacao.RECUSADO) {
                Ministeriado ministeriado = integrante.getMinisteriado();
                String motivo = integrante.getMotivoRecusa() == null ? "" : ": " + integrante.getMotivoRecusa();
                avisos.add(new Aviso(TipoAviso.INTEGRANTE_RECUSOU,
                        nome(ministeriado) + " recusou a escala" + motivo + ".", ministeriado.getId(), null, null));
            }
        }
        return avisos;
    }

    /**
     * Para cada função da escala, se todos os integrantes nela estão em {@code PREPARACAO}
     * naquela função. O tipo é o atual do ministeriado; se ele não tem mais a função, não conta
     * como preparação.
     */
    private static List<Aviso> funcoesSoComPreparacao(List<EscalaIntegrante> integrantes) {
        Map<Long, Funcao> funcoes = new LinkedHashMap<>();
        Map<Long, Boolean> soPreparacao = new LinkedHashMap<>();
        for (EscalaIntegrante integrante : integrantes) {
            for (Funcao funcao : integrante.getFuncoes()) {
                boolean emPreparacao = integrante.getMinisteriado().tipoNaFuncao(funcao)
                        .map(tipo -> tipo == TipoMinisteriado.PREPARACAO)
                        .orElse(false);
                funcoes.putIfAbsent(funcao.getId(), funcao);
                soPreparacao.merge(funcao.getId(), emPreparacao, Boolean::logicalAnd);
            }
        }
        return funcoes.values().stream()
                .filter(funcao -> soPreparacao.get(funcao.getId()))
                .sorted(Comparator.comparing(Funcao::getNome))
                .map(funcao -> new Aviso(TipoAviso.FUNCAO_SO_PREPARACAO,
                        "A função " + funcao.getNome() + " está só com ministeriados em preparação.",
                        null, funcao.getId(), null))
                .toList();
    }

    private static String nome(Ministeriado ministeriado) {
        return ministeriado.getPessoa().getNome();
    }
}
