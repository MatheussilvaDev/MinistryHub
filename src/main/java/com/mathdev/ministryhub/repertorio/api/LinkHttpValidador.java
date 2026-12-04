package com.mathdev.ministryhub.repertorio.api;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.repertorio.domain.Links;

/** Validador de {@link LinkHttp}. A regra é a mesma que a {@code Musica} confere ao gravar. */
public class LinkHttpValidador implements ConstraintValidator<LinkHttp, String> {

    @Override
    public boolean isValid(@Nullable String valor, ConstraintValidatorContext contexto) {
        return valor == null || Links.ehHttp(valor);
    }
}
