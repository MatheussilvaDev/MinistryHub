package com.mathdev.ministryhub.controller;

import com.mathdev.ministryhub.dto.MinisterioDTO;
import com.mathdev.ministryhub.model.Ministerio;
import com.mathdev.ministryhub.service.MinisterioService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/ministerio")
public class MinisterioController {

    private final MinisterioService ministerioService;

    @GetMapping
    public ResponseEntity<List<Ministerio>> findAll(){
        return ResponseEntity.ok(ministerioService.findAll());
    }

    @PostMapping
    public ResponseEntity<MinisterioDTO> save(@RequestBody MinisterioDTO ministerioDTO){
        return ResponseEntity.ok(ministerioService.save(ministerioDTO));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteById(@PathVariable Long id){
        ministerioService.deleteById(id);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<MinisterioDTO> updateById(@PathVariable Long id, @RequestBody MinisterioDTO dto){
        return ResponseEntity.ok(ministerioService.updateById(id, dto));
    }

}
