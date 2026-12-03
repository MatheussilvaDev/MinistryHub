package com.mathdev.ministryhub.controller;

import com.mathdev.ministryhub.dto.UsuarioDTO;
import com.mathdev.ministryhub.service.UsuarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;

    @PostMapping
    public ResponseEntity<Void> createUsuario(@Valid @RequestBody UsuarioDTO usuarioDTO){
        usuarioService.save(usuarioDTO);
        return ResponseEntity.ok().build();
    }

    @GetMapping
    public ResponseEntity<List<UsuarioDTO>> list(){
        return ResponseEntity.ok(usuarioService.list());
    }

    @GetMapping("/{id}")
    public UsuarioDTO findById(@PathVariable Long id){
        return usuarioService.findById(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteById(@PathVariable Long id){
        usuarioService.deleteById(id);
        return ResponseEntity.ok().build();
    }

}
