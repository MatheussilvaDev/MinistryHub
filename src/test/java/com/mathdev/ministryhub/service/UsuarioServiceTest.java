package com.mathdev.ministryhub.service;

import com.mathdev.ministryhub.repository.UsuarioRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    Argu

    @InjectMocks
    private UsuarioService usuarioService;

    @Nested
    class list{

        @Test
        void shouldListAllUsersWithSuccess(){
            //Arrange

            doNothing().when(usuarioRepository)

            //Act
            //Assert
        }

    }

}