package com.mathdev.ministryhub.shared.infra;

import java.lang.reflect.RecordComponent;
import java.util.Iterator;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.media.Schema;

/**
 * Diz no documento OpenAPI quais campos dos DTOs sempre vêm preenchidos e quais podem vir
 * {@code null}, com a mesma regra que o código já segue: todo componente de um {@code record} é
 * obrigatório, menos os marcados com {@code @Nullable}, que aceitam {@code null}.
 *
 * <p>Sem isso, o springdoc marca como obrigatórios só os campos com {@code @NotNull} ou
 * {@code @NotBlank} (os de entrada) e deixa todo campo de resposta como opcional. Quem gera
 * tipos a partir do documento (o frontend, com {@code openapi-typescript}) receberia um
 * {@code id?: number} em toda resposta e teria que tratar ausências que nunca acontecem.
 *
 * <p>O springdoc encontra este conversor por ser um bean de {@link ModelConverter}.
 */
@Component
class CamposDosRecordsNaDocumentacao implements ModelConverter {

    private static final String PREFIXO_REFERENCIA = "#/components/schemas/";

    @Override
    public @Nullable Schema<?> resolve(
            AnnotatedType tipo, ModelConverterContext contexto, Iterator<ModelConverter> proximos) {
        if (!proximos.hasNext()) {
            return null;
        }
        Schema<?> schema = proximos.next().resolve(tipo, contexto, proximos);
        Class<?> classe = Json.mapper().constructType(tipo.getType()).getRawClass();
        Schema<?> modelo = modeloDe(schema, contexto);
        if (classe.isRecord() && modelo != null && modelo.getProperties() != null) {
            marcarCampos(classe, modelo);
        }
        return schema;
    }

    /**
     * O springdoc devolve o modelo inteiro ou só uma referência a ele; nesse caso, o modelo está
     * entre os já definidos no contexto.
     */
    private static @Nullable Schema<?> modeloDe(@Nullable Schema<?> schema, ModelConverterContext contexto) {
        if (schema == null || schema.get$ref() == null) {
            return schema;
        }
        String nome = schema.get$ref().replace(PREFIXO_REFERENCIA, "");
        return contexto.getDefinedModels().get(nome);
    }

    private static void marcarCampos(Class<?> classe, Schema<?> modelo) {
        for (RecordComponent componente : classe.getRecordComponents()) {
            Schema<?> campo = modelo.getProperties().get(componente.getName());
            if (campo == null) {
                continue;
            }
            if (componente.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
                modelo.getProperties().put(componente.getName(), aceitandoNull(campo));
            } else if (modelo.getRequired() == null || !modelo.getRequired().contains(componente.getName())) {
                modelo.addRequiredItem(componente.getName());
            }
        }
    }

    /**
     * No OpenAPI 3.1, {@code null} é um tipo como outro qualquer. Uma referência a outro modelo
     * não aceita tipo ao lado, então vira "o modelo ou {@code null}".
     */
    private static Schema<?> aceitandoNull(Schema<?> campo) {
        if (campo.get$ref() != null) {
            Schema<Object> soNull = new Schema<>();
            soNull.addType("null");
            return new Schema<>().anyOf(List.of(campo, soNull));
        }
        if (campo.getTypes() != null && !campo.getTypes().contains("null")) {
            campo.addType("null");
        }
        return campo;
    }
}
