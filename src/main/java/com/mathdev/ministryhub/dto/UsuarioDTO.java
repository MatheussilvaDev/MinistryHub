package com.mathdev.ministryhub.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import org.hibernate.validator.constraints.UniqueElements;
import org.springframework.cglib.core.Local;

import java.time.LocalDateTime;

@Builder
public record UsuarioDTO (
        Long id,
        String nome,
        @NotBlank(message = "O e-mail é obrigatório")
        @Email(message = "Este e-mail é inválido")
        String email,
        String senha
){
}
