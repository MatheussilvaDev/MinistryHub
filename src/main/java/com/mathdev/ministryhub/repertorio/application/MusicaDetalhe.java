package com.mathdev.ministryhub.repertorio.application;

import com.mathdev.ministryhub.repertorio.domain.Musica;

/**
 * A música como o serviço devolve: a entidade, com momentos e tons já carregados, e se ela pode
 * ser excluída agora (calculado na hora, nunca gravado).
 */
public record MusicaDetalhe(Musica musica, boolean podeExcluir) {
}
