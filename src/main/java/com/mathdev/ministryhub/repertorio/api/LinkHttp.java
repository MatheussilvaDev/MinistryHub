package com.mathdev.ministryhub.repertorio.api;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * O texto, quando informado, é uma URL {@code http} ou {@code https} (regra em
 * {@code Links.ehHttp}). {@code null} é válido; para exigir o campo, some {@code @NotBlank}.
 */
@Documented
@Constraint(validatedBy = LinkHttpValidador.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface LinkHttp {

    String message() default "Deve ser uma URL http ou https.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
