package com.mathdev.ministryhub.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "ministerio")
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class Ministerio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nome;

    private final LocalDateTime criadoEm = LocalDateTime.now();

    private String cadastradoPor;
}
