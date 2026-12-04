package com.mathdev.ministryhub.shared.infra;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.mathdev.ministryhub.MinistryhubApplication;
import com.mathdev.ministryhub.shared.api.ApiPaths;

/**
 * Aplica o prefixo {@code /api/v1} aos controllers da aplicação.
 *
 * <p>O filtro por pacote evita prefixar controllers de bibliotecas (Swagger UI, Actuator),
 * que continuam em {@code /swagger-ui.html}, {@code /v3/api-docs} e {@code /actuator/health}.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.addPathPrefix(ApiPaths.PREFIXO,
                HandlerTypePredicate.forBasePackageClass(MinistryhubApplication.class)
                        .and(HandlerTypePredicate.forAnnotation(RestController.class)));
    }
}
