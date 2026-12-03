package com.mathdev.ministryhub.service;

import com.mathdev.ministryhub.dto.UsuarioDTO;
import com.mathdev.ministryhub.exception.ResourceNotFoundException;
import com.mathdev.ministryhub.mapper.UsuarioMapper;
import com.mathdev.ministryhub.model.Usuario;
import com.mathdev.ministryhub.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final UsuarioMapper usuarioMapper;

    public List<UsuarioDTO> list(){
        return usuarioMapper.toDtoList(usuarioRepository.findAll());
    }

    public UsuarioDTO findById(Long id){
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        return usuarioMapper.toDto(usuario);
    }

    public void save(UsuarioDTO usuarioDTO) {

        Usuario usuario = usuarioMapper.toEntity(usuarioDTO);
        usuarioRepository.save(usuario);
    }
//REGRA DE NEGOCIO: deve atualizar somente os campos que foram alterados

//    public UsuarioDTO updateById(Long id, MinisterioDTO dto){
//
//        Usuario usuario = usuarioRepository.findById(id)
//                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
//
//        usuario.builder()
//                .nome()
//
//    }

    public void deleteById(Long id){
        if(!existsById(id)){
            throw new ResourceNotFoundException("Usuário não encontrado.");
        }

        usuarioRepository.deleteById(id);
    }

    public boolean existsById(Long id){
        return usuarioRepository.existsById(id);
    }
}
