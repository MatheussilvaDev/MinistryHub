package com.mathdev.ministryhub.repertorio.domain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.Nullable;

import com.mathdev.ministryhub.funcao.domain.TipoFuncao;
import com.mathdev.ministryhub.ministeriado.domain.Ministeriado;
import com.mathdev.ministryhub.shared.domain.EntidadeAuditavel;
import com.mathdev.ministryhub.shared.domain.RegraNegocioException;

/**
 * Uma música do repertório do ministério. <b>A letra não é guardada</b>, só os links de cifra e
 * de referência (direito autoral; ver ADR 0009).
 *
 * <p>Por ministério ({@code @TenantId}). A mesma música (título e artista, sem diferenciar
 * maiúsculas e acentos) não se repete no ministério; quem confere é o serviço, com o índice
 * único do banco como rede de segurança.
 *
 * <p>Invariantes, garantidas aqui:
 * <ul>
 *   <li>um momento desativado não entra em vínculo novo, mas um vínculo que já existia com ele
 *       continua (a mesma regra das funções do ministeriado);</li>
 *   <li>tom por vocalista só para ministeriado ativo com alguma função de voz, um por vocalista.</li>
 * </ul>
 *
 * <p>Os momentos são um {@code @ManyToMany} simples, porque o vínculo não tem dado próprio; o
 * tom por vocalista tem (o tom), por isso é a entidade {@link TomVocalista}.
 */
@Entity
@Table(name = "musica")
public class Musica extends EntidadeAuditavel {

    public static final int TITULO_MAX = 150;
    public static final int ARTISTA_MAX = 120;
    public static final int OBSERVACOES_MAX = 500;

    static final String SEM_FUNCAO_DE_VOZ = "Este ministeriado não tem função de voz.";
    static final String VOCALISTA_INATIVO = "Ministeriado inativo não pode ter tom definido.";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Preenchido pelo Hibernate com o ministério da sessão ao inserir; nunca vem da requisição. */
    @TenantId
    @Column(name = "ministerio_id", nullable = false, updatable = false)
    private Long ministerioId;

    @Column(nullable = false, length = TITULO_MAX)
    private String titulo;

    @Column(length = ARTISTA_MAX)
    private @Nullable String artista;

    @Convert(converter = TomConverter.class)
    @Column(name = "tom_original", length = Tom.TAMANHO_MAX)
    private @Nullable Tom tomOriginal;

    @Column(name = "link_cifra", length = Links.TAMANHO_MAX)
    private @Nullable String linkCifra;

    @Column(name = "link_referencia", length = Links.TAMANHO_MAX)
    private @Nullable String linkReferencia;

    @Column(length = OBSERVACOES_MAX)
    private @Nullable String observacoes;

    @Column(nullable = false)
    private boolean ativa;

    @ManyToMany
    @JoinTable(
            name = "musica_momento",
            joinColumns = @JoinColumn(name = "musica_id"),
            inverseJoinColumns = @JoinColumn(name = "momento_id"))
    private Set<MomentoLiturgico> momentos = new HashSet<>();

    @OneToMany(mappedBy = "musica", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TomVocalista> tonsVocalistas = new ArrayList<>();

    protected Musica() {
        // Exigido pelo JPA.
    }

    /**
     * Nova música, sempre ativa e sem tons por vocalista.
     *
     * @throws RegraNegocioException se algum momento estiver desativado (409)
     */
    public static Musica criar(DadosMusica dados, Collection<MomentoLiturgico> momentos) {
        Musica musica = new Musica();
        musica.ativa = true;
        musica.alterar(dados, momentos);
        return musica;
    }

    /**
     * Troca os dados e a lista inteira de momentos, como chegam no {@code PUT}. Os tons por
     * vocalista não mudam. Tudo é conferido antes da primeira alteração: se algo for inválido,
     * nada muda.
     *
     * @throws RegraNegocioException se um momento novo na lista estiver desativado (409)
     */
    public void alterar(DadosMusica dados, Collection<MomentoLiturgico> novosMomentos) {
        String tituloValido = tituloValido(dados.titulo());
        String artistaValido = opcional(dados.artista(), ARTISTA_MAX, "Artista");
        String linkCifraValido = link(dados.linkCifra(), "cifra");
        String linkReferenciaValido = link(dados.linkReferencia(), "referência");
        String observacoesValidas = opcional(dados.observacoes(), OBSERVACOES_MAX, "Observações");
        Objects.requireNonNull(novosMomentos, "novosMomentos");
        for (MomentoLiturgico momento : novosMomentos) {
            if (!temMomento(momento) && !momento.isAtivo()) {
                throw new RegraNegocioException(
                        "O momento " + momento.getNome() + " está desativado e não pode ser vinculado.");
            }
        }

        this.titulo = tituloValido;
        this.artista = artistaValido;
        this.tomOriginal = dados.tomOriginal();
        this.linkCifra = linkCifraValido;
        this.linkReferencia = linkReferenciaValido;
        this.observacoes = observacoesValidas;
        momentos.removeIf(atual -> novosMomentos.stream().noneMatch(novo -> mesmoMomento(atual, novo)));
        for (MomentoLiturgico novo : novosMomentos) {
            if (!temMomento(novo)) {
                momentos.add(novo);
            }
        }
    }

    /** Idempotente. */
    public void ativar() {
        this.ativa = true;
    }

    /** Idempotente. Desativada, some da busca padrão e não entra em escalas novas (regra na {@code Escala}). */
    public void desativar() {
        this.ativa = false;
    }

    /**
     * Define o tom do vocalista nesta música, ou troca o que ele já tinha. O ministeriado chega
     * do serviço já filtrado pelo ministério da requisição e com as funções carregadas.
     *
     * @throws RegraNegocioException se o ministeriado estiver inativo ou não tiver função de voz (409)
     */
    public void definirTom(Ministeriado vocalista, Tom tom) {
        Objects.requireNonNull(tom, "tom");
        if (!vocalista.isAtivo()) {
            throw new RegraNegocioException(VOCALISTA_INATIVO);
        }
        if (!vocalista.temFuncaoDoTipo(TipoFuncao.VOZ)) {
            throw new RegraNegocioException(SEM_FUNCAO_DE_VOZ);
        }
        tomDe(vocalista.getId()).ifPresentOrElse(
                existente -> existente.alterarTom(tom),
                () -> tonsVocalistas.add(new TomVocalista(this, vocalista, tom)));
    }

    /** Remove o tom do vocalista. Devolve {@code false} se ele não tinha tom nesta música. */
    public boolean removerTom(Long ministeriadoId) {
        return tonsVocalistas.removeIf(tom -> tom.getMinisteriado().getId().equals(ministeriadoId));
    }

    /** O tom do vocalista nesta música, se ele tiver um. A escala usa como tom padrão. */
    public Optional<Tom> tomDoVocalista(Long ministeriadoId) {
        return tomDe(ministeriadoId).map(TomVocalista::getTom);
    }

    private Optional<TomVocalista> tomDe(Long ministeriadoId) {
        return tonsVocalistas.stream()
                .filter(tom -> tom.getMinisteriado().getId().equals(ministeriadoId))
                .findFirst();
    }

    private boolean temMomento(MomentoLiturgico momento) {
        return momentos.stream().anyMatch(atual -> mesmoMomento(atual, momento));
    }

    /** Mesma instância ou mesmo id, como {@code Ministeriado.mesmaFuncao}. */
    private static boolean mesmoMomento(MomentoLiturgico a, MomentoLiturgico b) {
        return a == b || (a.getId() != null && a.getId().equals(b.getId()));
    }

    /**
     * A API já valida o corpo antes de chegar aqui (ver {@code SalvarMusicaRequest}); estas
     * checagens garantem a regra para qualquer outro chamador, por isso um valor inválido aqui é
     * erro de programação.
     */
    private static String tituloValido(String titulo) {
        Objects.requireNonNull(titulo, "titulo");
        String limpo = titulo.strip();
        if (limpo.isEmpty() || limpo.length() > TITULO_MAX) {
            throw new IllegalArgumentException("Título deve ter entre 1 e " + TITULO_MAX + " caracteres.");
        }
        return limpo;
    }

    /** Texto opcional: em branco vira {@code null}; senão, sem espaços nas pontas e até {@code max}. */
    private static @Nullable String opcional(@Nullable String texto, int max, String campo) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpo = texto.strip();
        if (limpo.length() > max) {
            throw new IllegalArgumentException(campo + " deve ter no máximo " + max + " caracteres.");
        }
        return limpo;
    }

    private static @Nullable String link(@Nullable String texto, String qual) {
        String limpo = opcional(texto, Links.TAMANHO_MAX, "Link de " + qual);
        if (limpo != null && !Links.ehHttp(limpo)) {
            throw new IllegalArgumentException("Link de " + qual + " deve ser uma URL http ou https.");
        }
        return limpo;
    }

    public Long getId() {
        return id;
    }

    public Long getMinisterioId() {
        return ministerioId;
    }

    public String getTitulo() {
        return titulo;
    }

    public @Nullable String getArtista() {
        return artista;
    }

    public @Nullable Tom getTomOriginal() {
        return tomOriginal;
    }

    public @Nullable String getLinkCifra() {
        return linkCifra;
    }

    public @Nullable String getLinkReferencia() {
        return linkReferencia;
    }

    public @Nullable String getObservacoes() {
        return observacoes;
    }

    public boolean isAtiva() {
        return ativa;
    }

    /** Só leitura: os momentos mudam por {@link #alterar}. */
    public Set<MomentoLiturgico> getMomentos() {
        return Collections.unmodifiableSet(momentos);
    }

    /** Só leitura: os tons mudam por {@link #definirTom} e {@link #removerTom}. */
    public List<TomVocalista> getTonsVocalistas() {
        return Collections.unmodifiableList(tonsVocalistas);
    }
}
