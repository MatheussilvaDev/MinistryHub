package com.mathdev.ministryhub.repertorio.api;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.repertorio.domain.DadosMusica;
import com.mathdev.ministryhub.repertorio.domain.Links;
import com.mathdev.ministryhub.repertorio.domain.Musica;
import com.mathdev.ministryhub.repertorio.domain.Tom;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Corpo de {@code POST /musicas} e {@code PUT /musicas/{id}}. Não tem campo de letra, de
 * propósito (ADR 0009), nem {@code ministerioId}: o ministério vem do cabeçalho.
 *
 * <p>O construtor compacto limpa os textos antes da validação: tira os espaços das pontas,
 * transforma texto em branco em {@code null} nos campos opcionais e normaliza o tom
 * ({@code "c#M"} vira {@code "C#m"}), para que a validação veja o mesmo valor que será gravado.
 *
 * @param momentoIds ausente vale como lista vazia; ids repetidos contam uma vez
 */
@Schema(description = "Não há campo de letra, de propósito: a música guarda só links (ADR 0009).")
public record SalvarMusicaRequest(
        @Schema(example = "Noite de Paz")
        @NotBlank(message = "Título é obrigatório.")
        @Size(max = Musica.TITULO_MAX, message = "Título deve ter no máximo {max} caracteres.")
        String titulo,

        @Schema(description = "Título e artista não se repetem no ministério.", example = "Franz Gruber")
        @Size(max = Musica.ARTISTA_MAX, message = "Artista deve ter no máximo {max} caracteres.")
        @Nullable String artista,

        @Schema(description = "Nota de A a G, com # ou b, e m para menor.", example = "G")
        @Pattern(regexp = Tom.PADRAO, message = "Tom inválido. Use a nota de A a G, com # ou b e m para menor (ex.: C#m).")
        @Nullable String tomOriginal,

        @Schema(description = "URL http ou https.", example = "https://www.cifraclub.com.br/")
        @LinkHttp
        @Size(max = Links.TAMANHO_MAX, message = "Link deve ter no máximo {max} caracteres.")
        @Nullable String linkCifra,

        @Schema(description = "URL http ou https de uma gravação.", example = "https://www.youtube.com/")
        @LinkHttp
        @Size(max = Links.TAMANHO_MAX, message = "Link deve ter no máximo {max} caracteres.")
        @Nullable String linkReferencia,

        @Schema(example = "Introdução só no teclado.")
        @Size(max = Musica.OBSERVACOES_MAX, message = "Observações devem ter no máximo {max} caracteres.")
        @Nullable String observacoes,

        @Schema(description = "Momentos litúrgicos em que a música cabe. No PUT, substitui a lista inteira.")
        @Nullable List<@NotNull(message = "Momento não pode ser nulo.") Long> momentoIds) {

    public SalvarMusicaRequest {
        titulo = titulo == null ? null : titulo.strip();
        artista = limpo(artista);
        tomOriginal = tomOriginal == null || tomOriginal.isBlank() ? null : Tom.normalizar(tomOriginal);
        linkCifra = limpo(linkCifra);
        linkReferencia = limpo(linkReferencia);
    }

    DadosMusica paraDados() {
        Tom tom = tomOriginal == null ? null : Tom.de(tomOriginal);
        return new DadosMusica(titulo, artista, tom, linkCifra, linkReferencia, observacoes);
    }

    List<Long> momentoIdsOuVazia() {
        return momentoIds == null ? List.of() : momentoIds;
    }

    private static @Nullable String limpo(@Nullable String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
