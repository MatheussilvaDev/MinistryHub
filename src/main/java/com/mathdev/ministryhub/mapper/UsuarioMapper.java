package com.mathdev.ministryhub.mapper;

import com.mathdev.ministryhub.dto.UsuarioDTO;
import com.mathdev.ministryhub.model.Usuario;
import jakarta.validation.Valid;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface UsuarioMapper {

    UsuarioDTO toDto(Usuario usuario);
    Usuario toEntity(UsuarioDTO dto);

    List<Usuario> toEntityList(List<UsuarioDTO> dtos);
    List<UsuarioDTO> toDtoList(List<Usuario> usuarios);
}
