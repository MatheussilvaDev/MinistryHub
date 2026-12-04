package com.mathdev.ministryhub.escala.api;

import java.time.OffsetDateTime;

import com.mathdev.ministryhub.shared.infra.RelogioConfig;

/**
 * O {@code timestamptz} guarda o instante, e não o offset em que a data chegou. Na resposta, as
 * datas da escala saem no fuso do ministério ({@code -03:00}), qualquer que seja o fuso do
 * servidor ou o offset enviado.
 */
final class Datas {

    private Datas() {
    }

    static OffsetDateTime noFusoDoMinisterio(OffsetDateTime data) {
        return data.atZoneSameInstant(RelogioConfig.FUSO).toOffsetDateTime();
    }
}
