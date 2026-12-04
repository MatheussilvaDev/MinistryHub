package com.mathdev.ministryhub.ministerio.domain;

/**
 * Publicado quando um ministério é criado, dentro da mesma transação.
 *
 * <p>Outros módulos reagem a ele sem que {@code ministerio} dependa deles: na etapa 4, o módulo
 * {@code funcao} escuta este evento com {@code @EventListener} (síncrono) para criar as funções
 * padrão. Como o ouvinte roda na mesma transação, uma falha nele desfaz a criação do ministério.
 */
public record MinisterioCriado(Long ministerioId) {
}
