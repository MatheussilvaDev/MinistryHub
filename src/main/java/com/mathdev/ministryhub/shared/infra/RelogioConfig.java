package com.mathdev.ministryhub.shared.infra;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * O relógio da aplicação, no fuso dos ministérios atendidos. Quem precisa de "hoje" recebe este
 * {@link Clock} em vez de chamar {@code LocalDate.now()}, para que os testes possam fixar a data.
 */
@Configuration
public class RelogioConfig {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @Bean
    Clock relogio() {
        return Clock.system(FUSO);
    }
}
