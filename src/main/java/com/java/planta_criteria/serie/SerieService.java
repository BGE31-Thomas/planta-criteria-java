package com.java.planta_criteria.serie;

import com.java.planta_criteria.observation.ObservationRepository;
import com.java.planta_criteria.observation.ObservationService;
import com.java.planta_criteria.observation.dto.ObservationDto;
import com.java.planta_criteria.serie.dto.SerieCreateDto;
import com.java.planta_criteria.serie.dto.SerieDto;
import com.java.planta_criteria.serie.dto.SerieObservationCreateDto;
import com.java.planta_criteria.serie.dto.SerieObservationDto;
import com.java.planta_criteria.serie.dto.SerieSearchDto;
import com.java.planta_criteria.user.UserNotFoundException;
import com.java.planta_criteria.user.UserRepository;
import com.java.planta_criteria.user.Users;
import com.java.planta_criteria.utils.SlugUtils;


import java.util.List;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class SerieService {

    private final ObservationRepository observationRepository;
    private final SerieRepository serieRepository;
    private final SerieMapper serieMapper;
    private final UserRepository userRepository;
    private final ObservationService observationService;


    public SerieService(
        SerieRepository serieRepository,
        UserRepository userRepository,
        SerieMapper serieMapper,
        ObservationService observationService,
        ObservationRepository observationRepository
        
    ) {
        this.serieRepository = serieRepository;
        this.userRepository = userRepository;
        this.serieMapper = serieMapper;
        this.observationService = observationService;
        this.observationRepository = observationRepository;
       
    }

    public SerieDto findById(
        Integer id,
        String slug,
        String userEmail
    ) {
        Serie serie = serieRepository
            .findByIdAndUserEmail(id, userEmail)
            .orElseThrow(() ->
                new SerieNotFoundException(id)
            );

        if (!SlugUtils.toSlug(serie.getIntitule()).equals(slug)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Le slug fourni est incorrect."
            );
        }

        return serieMapper.toDto(serie);
    }

    @Transactional
    public SerieObservationDto createWithObservation(
        SerieObservationCreateDto dto,
        String userEmail
    ) {
        // 1. Récupération de l'utilisateur
        Users user = userRepository.findByEmail(
            Objects.requireNonNull(userEmail)
        ).orElseThrow(() ->
            new UserNotFoundException(userEmail)
        );

        // 2. Création de la série
        Serie serie = new Serie();

        serie.setIntitule(dto.getIntitule());
        serie.setLieu(dto.getLieu());
        serie.setDate(dto.getDate());
        serie.setUser(user);

        Serie savedSerie = serieRepository.save(serie);

        // 3. Création de l'observation et de ses critères
        ObservationDto observation = observationService.createWithCriteresSerie(
            savedSerie.getId(),
            dto.getPlanteId(),
            userEmail
        );

        // 4. Retour des deux objets
        return new SerieObservationDto(
            serieMapper.toSearchDto(savedSerie),
            observation
        );
    }

    @Transactional
    public SerieSearchDto create(SerieCreateDto dto, String userEmail) {

        Serie serie = new Serie();

        serie.setIntitule(dto.getIntitule());
        serie.setLieu(dto.getLieu());
        serie.setDate(dto.getDate());
       
        Users user = userRepository.findByEmail(Objects.requireNonNull(
            userEmail,
            "L'identifiant de l'utilisateur ne peut pas être null"
        ))
        .orElseThrow(() ->
            new UserNotFoundException(userEmail)
        );

        serie.setUser(user);

        Serie saved =
            serieRepository.save(serie);

        return serieMapper.toSearchDto(saved);
    }

    @Transactional(readOnly = true)
    public List<SerieSearchDto> getAllByUser(String userEmail) {

        return serieRepository.findAllByUserEmail(userEmail)
            .stream()
            .map(serieMapper::toSearchDto)
            .toList();
    }

    @Transactional
    public ObservationDto addObservation(
        Integer serieId,
        Integer planteId,
        String userEmail
    ) {

        // Vérifier que la collection appartient à l'utilisateur
        serieRepository.findByIdAndUserEmail(
            serieId,
            userEmail
        ).orElseThrow(() ->
            new SerieNotFoundException(serieId)
        );

        // Vérifier si la plante est déjà présente
        boolean existe = observationRepository
            .existsBySerieIdAndPlanteCdNom(serieId, planteId);

        if (existe) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Cette plante est déjà présente dans cette collection."
            );
        }

        // Créer l'observation et ses critères
        ObservationDto observation =
            observationService.createWithCriteresSerie(serieId, planteId, userEmail);

        return observation;
    }

}

