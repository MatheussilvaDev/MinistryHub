package com.mathdev.ministryhub.service;

import com.mathdev.ministryhub.dto.MinisterioDTO;
import com.mathdev.ministryhub.exception.ResourceConflictException;
import com.mathdev.ministryhub.exception.ResourceNotFoundException;
import com.mathdev.ministryhub.mapper.MinisterioMapper;
import com.mathdev.ministryhub.model.Ministerio;
import com.mathdev.ministryhub.repository.MinisterioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MinisterioService {

    private final MinisterioRepository repository;
    private final MinisterioMapper mapper;

    public MinisterioDTO save(MinisterioDTO dto){

        if(existsByNomeIgnoreCase(dto.nome())){
            throw new ResourceConflictException("Ministério já existe na base de dados.");
        }

        Ministerio ministerio = repository.save(mapper.toEntity(dto));
        return mapper.toDTO(ministerio);
    }

    public List<Ministerio> findAll(){
        return repository.findAll();
    }

    public MinisterioDTO updateById(Long id, MinisterioDTO dto){
        Ministerio entity = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Ministério não encontrado."));
        entity.setNome(dto.nome());

        return mapper.toDTO(repository.save(entity));
    }

    public void deleteById(Long id){
        if(!existsById(id)){
            throw new ResourceNotFoundException("Ministério não encontrado");
        }

        repository.deleteById(id);
    }

    public Boolean existsById(Long id){
        return repository.existsById(id);
    }

    public Boolean existsByNomeIgnoreCase(String nome){

        String formattedNome = nome.strip();
        return repository.existsByNomeIgnoreCase(formattedNome);
    }
}
