package com.mathdev.ministryhub.repertorio.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import org.jspecify.annotations.Nullable;

/**
 * Grava o {@link Tom} como texto ({@code varchar(4)}). Aplicado campo a campo com
 * {@code @Convert}, e não com {@code autoApply}, para que fique visível em cada entidade.
 */
@Converter
public class TomConverter implements AttributeConverter<Tom, String> {

    @Override
    public @Nullable String convertToDatabaseColumn(@Nullable Tom tom) {
        return tom == null ? null : tom.valor();
    }

    @Override
    public @Nullable Tom convertToEntityAttribute(@Nullable String valor) {
        return valor == null ? null : new Tom(valor);
    }
}
