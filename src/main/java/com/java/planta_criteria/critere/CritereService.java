package com.java.planta_criteria.critere;

import com.java.planta_criteria.critere.dto.CritereCreateDto;
import com.java.planta_criteria.critere.dto.CritereDto;
import com.java.planta_criteria.critere.dto.CritereUpdateDto;

import com.java.planta_criteria.source.SourceRepository;
import com.java.planta_criteria.source.SourceNotFoundException;

import com.java.planta_criteria.taxref.Taxref;
import com.java.planta_criteria.taxref.TaxrefRepository;
import com.java.planta_criteria.user.UserRepository;
import com.java.planta_criteria.user.Users;
import com.java.planta_criteria.utils.SlugUtils;
import com.java.planta_criteria.taxref.TaxrefNotFoundException;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.java.planta_criteria.source.Source;

import java.util.List;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class CritereService {

    private final CritereRepository critereRepository;
    private final TaxrefRepository taxrefRepository;
    private final SourceRepository sourceRepository;
    private final CritereMapper critereMapper;
    private final UserRepository userRepository;

    public CritereService(
        CritereRepository critereRepository,
        TaxrefRepository taxrefRepository,
        CritereMapper critereMapper,
        SourceRepository sourceRepository,
        UserRepository userRepository
    ) {
        this.critereRepository = critereRepository;
        this.taxrefRepository = taxrefRepository;
        this.critereMapper = critereMapper;
        this.sourceRepository = sourceRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<CritereDto> findByPlante(Integer planteId, String slug) {

        Taxref plante = taxrefRepository.findById(
            Objects.requireNonNull(planteId, "L'identifiant de la plante ne peut pas être null")
        )
            .orElseThrow(() ->
                new TaxrefNotFoundException(planteId)
            );

        if(SlugUtils.toSlug(plante.getNomCompletHtml()).equals(slug) == false) {
    
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Le slug fourni est incorrect."
            );
        }

        return critereRepository
            .findByPlante(plante)
            .stream()
            .map(critereMapper::toSearchDto)
            .toList();
    }

  
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public CritereDto create(
        CritereCreateDto dto,
        String userEmail
    ) {
        Users user = userRepository.findByEmail(userEmail)
        .orElseThrow(() ->
            new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Utilisateur introuvable."
            )
        );

        Integer planteId = Objects.requireNonNull(
            dto.getPlante_id(),
            "L'identifiant de la plante ne peut pas être null"
        );

        Taxref plante = taxrefRepository.findById(planteId)
            .orElseThrow(() ->
                new TaxrefNotFoundException(planteId)
            );

        Source source = sourceRepository.findById(Objects.requireNonNull(
            dto.getSource_id(),
            "L'identifiant de la source ne peut pas être null"
        ))
            .orElseThrow(() ->
                new SourceNotFoundException(dto.getSource_id())
            );

        Critere critere = new Critere();

        critere.setPlante(plante);
        critere.setSource(source);
        critere.setOrgane(dto.getOrgane());
        critere.setDescription(dto.getDescription());
        critere.setUsers(user);

        Critere saved =
            critereRepository.save(critere);

        return critereMapper.toSearchDto(saved);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public CritereDto update(
        Integer critere_id,
        CritereUpdateDto dto,
        String slug
    ) {

        if (
            dto.id() != null
            && !Objects.equals(critere_id, dto.id())
        ) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Les identifiants du critère ne correspondent pas."
            );
        }

        Critere critere = critereRepository
            .findById(Objects.requireNonNull(critere_id))
            .orElseThrow(() ->
                new CritereNotFoundException(critere_id)
            );

        if (!SlugUtils.toSlug(
            critere.getDescription()
        ).equals(slug)) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Le slug fourni est incorrect."
            );
        }

        // Interdire le changement de plante
        if (!Objects.equals(
            critere.getPlante().getCdNom(),
            dto.plante_id()
        )) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "La plante associée au critère ne peut pas être modifiée."
            );
        }

        Source source = sourceRepository
            .findById(
                Objects.requireNonNull(dto.source_id())
            )
            .orElseThrow(() ->
                new SourceNotFoundException(
                    dto.source_id()
                )
            );

        critere.setSource(source);
        critere.setOrgane(dto.organe());
        critere.setDescription(dto.description());

        Critere saved =
            critereRepository.save(critere);

        return critereMapper.toSearchDto(saved);
    }
}
