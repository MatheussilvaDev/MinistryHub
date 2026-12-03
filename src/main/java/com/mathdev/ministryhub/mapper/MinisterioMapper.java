package com.mathdev.ministryhub.mapper;

import com.mathdev.ministryhub.dto.MinisterioDTO;
import com.mathdev.ministryhub.model.Ministerio;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface MinisterioMapper {

    Ministerio toEntity(MinisterioDTO dto);
    MinisterioDTO toDTO(Ministerio entity);
}
