package com.mathdev.ministryhub.repertorio.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import com.mathdev.ministryhub.repertorio.domain.Tom;

import io.swagger.v3.oas.annotations.media.Schema;

/** Corpo de {@code PUT /musicas/{id}/tons/{ministeriadoId}}. O tom é normalizado antes da validação. */
public record DefinirTomVocalistaRequest(
        @Schema(description = "Normalizado: \" c#M \" vira C#m.", example = "A")
        @NotBlank(message = "Tom é obrigatório.")
        @Pattern(regexp = Tom.PADRAO, message = "Tom inválido. Use a nota de A a G, com # ou b e m para menor (ex.: C#m).")
        String tom) {

    public DefinirTomVocalistaRequest {
        tom = tom == null ? null : Tom.normalizar(tom);
    }
}
