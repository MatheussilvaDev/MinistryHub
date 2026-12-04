package com.mathdev.ministryhub.ministerio.application;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.mathdev.ministryhub.ministerio.domain.StatusMinisterio;
import com.mathdev.ministryhub.ministerio.infra.MinisterioRepository;
import com.mathdev.ministryhub.shared.domain.RecursoNaoEncontradoException;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;
import com.mathdev.ministryhub.shared.tenant.TipoAcesso;

class MinisterioAcessoVerificadorPorStatusTest {

    private final MinisterioRepository repositorio = mock(MinisterioRepository.class);
    private final MinisterioAcessoVerificadorPorStatus verificador = new MinisterioAcessoVerificadorPorStatus(repositorio);

    @ParameterizedTest
    @EnumSource(TipoAcesso.class)
    void ministerioInexistenteLancaNaoEncontrado(TipoAcesso acesso) {
        when(repositorio.buscarStatus(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> verificador.verificar(7L, acesso))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Ministério não encontrado.");
    }

    @ParameterizedTest
    @EnumSource(TipoAcesso.class)
    void ministerioAtivoAceitaLeituraEEscrita(TipoAcesso acesso) {
        when(repositorio.buscarStatus(7L)).thenReturn(Optional.of(StatusMinisterio.ATIVO));

        assertThatCode(() -> verificador.verificar(7L, acesso)).doesNotThrowAnyException();
    }

    @Test
    void ministerioInativoAceitaLeitura() {
        when(repositorio.buscarStatus(7L)).thenReturn(Optional.of(StatusMinisterio.INATIVO));

        assertThatCode(() -> verificador.verificar(7L, TipoAcesso.LEITURA)).doesNotThrowAnyException();
    }

    @Test
    void ministerioInativoRecusaEscrita() {
        when(repositorio.buscarStatus(7L)).thenReturn(Optional.of(StatusMinisterio.INATIVO));

        assertThatThrownBy(() -> verificador.verificar(7L, TipoAcesso.ESCRITA))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Ministério inativo não aceita alterações.");
    }
}
