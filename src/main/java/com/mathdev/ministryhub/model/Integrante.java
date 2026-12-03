package com.mathdev.ministryhub.model;

import com.mathdev.ministryhub.FuncaoMinisterio;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "integrante")
@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class Integrante {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ministerio_id")
    private Ministerio ministerio;

    @Enumerated(value = EnumType.STRING)
    private FuncaoMinisterio funcaoMinisterio;

    private boolean isAtivo;

    private LocalDateTime criadoEm;

    private String cadastradoPor;
}
