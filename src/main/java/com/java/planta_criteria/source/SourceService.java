package com.java.planta_criteria.source;

import com.java.planta_criteria.source.dto.SourceDto;
import com.java.planta_criteria.utils.SlugUtils;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class SourceService {

    private final SourceRepository sourceRepository;
    private final SourceMapper sourceMapper;

    public SourceService(
        SourceRepository sourceRepository,
        SourceMapper sourceMapper
    ) {
        this.sourceRepository = sourceRepository;
        this.sourceMapper = sourceMapper;
    }

    public List<SourceDto> findAll() {

        return sourceRepository.findAll()
            .stream()
            .map(sourceMapper::toSearchDto)
            .toList();
    }

    public SourceDto findById(Integer id, String slug) {

        Source source = sourceRepository.findById(Objects.requireNonNull(
            id,
            "L'identifiant de la source ne peut pas être null"
        ))
        .orElseThrow(() ->
            new SourceNotFoundException(id)
        );

        if(SlugUtils.toSlug(source.getTitre()).equals(slug) == false) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Le slug fourni ne correspond pas au titre de la source."
            );
        }

        return sourceMapper.toSearchDto(source);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public SourceDto create(SourceDto dto) {

        if (
            sourceRepository.countDuplicates(
                dto.getTitre(),
                dto.getAuteur(),
                dto.getAnnee()
            ) > 0
        ) {
            throw duplicateSource();
        }

        Source source = new Source();

        source.setTitre(dto.getTitre());
        source.setAuteur(dto.getAuteur());
        source.setAnnee(dto.getAnnee());

        Source saved = saveSource(source);

        return sourceMapper.toSearchDto(saved);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public SourceDto update(
        Integer source_id,
        SourceDto dto,
        String slug
    ) {

        if (
            dto.getId() != null
            && !Objects.equals(source_id, dto.getId())
        ) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Les identifiants de la source ne correspondent pas."
            );
        }

        Source source = sourceRepository
            .findById(Objects.requireNonNull(source_id))
            .orElseThrow(() ->
                new SourceNotFoundException(source_id)
            );

        if (!SlugUtils.toSlug(
            source.getTitre()
        ).equals(slug)) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Le slug fourni ne correspond pas au titre de la source."
            );
        }

        if (
            sourceRepository.countDuplicatesExcludingId(
                dto.getTitre(),
                dto.getAuteur(),
                dto.getAnnee(),
                source_id
            ) > 0
        ) {
            throw duplicateSource();
        }

        source.setTitre(dto.getTitre());
        source.setAuteur(dto.getAuteur());
        source.setAnnee(dto.getAnnee());

        Source saved = saveSource(source);

        return sourceMapper.toSearchDto(saved);
    }

    private ResponseStatusException duplicateSource() {

        return new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Cette source bibliographique existe déjà."
        );
    }

    private Source saveSource(Source source) {

        try {

            return sourceRepository.saveAndFlush(source);

        } catch (DataIntegrityViolationException exception) {

            Throwable cause = exception;

            while (cause != null) {

                if (
                    cause instanceof ConstraintViolationException violation
                    && "uq_source_titre_auteur_annee".equals(
                        violation.getConstraintName()
                    )
                ) {
                    throw duplicateSource();
                }

                cause = cause.getCause();
            }

            throw exception;
        }
    }
}
