package com.java.planta_criteria.image;


import net.coobird.thumbnailator.Thumbnails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.java.planta_criteria.critere.Critere;
import com.java.planta_criteria.critere.CritereRepository;
import com.java.planta_criteria.observation_critere.ObservationCritere;
import com.java.planta_criteria.observation_critere.ObservationCritereRepository;

import jakarta.persistence.EntityNotFoundException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
@Transactional
public class ImageService {

    private final ImageRepository imageRepository;
    private final ObservationCritereRepository observationCritereRepository;
    private final CritereRepository critereRepository;
    private final ImageStorageService imageStorageService;
    private static final Logger log = LoggerFactory.getLogger(ImageService.class);

    @Value("${app.upload.dir}")
    private String uploadDir;

    public ImageService(
        ObservationCritereRepository observationCritereRepository, 
        CritereRepository critereRepository,
        ImageRepository imageRepository,
        ImageStorageService imageStorageService
    ) {
        this.observationCritereRepository = observationCritereRepository;
        this.critereRepository = critereRepository;
        this.imageRepository = imageRepository;
        this.imageStorageService = imageStorageService;
    }

    @Transactional(rollbackFor = IOException.class)
    public Image uploadPourObservationCritere(
        MultipartFile file,
        Integer observationCritereId,
        String userEmail
    ) throws IOException {

        ObservationCritere observationCritere =
            observationCritereRepository
                .findByIdAndObservationSerieUserEmail(
                    observationCritereId,
                    userEmail
                )
                .orElseThrow(() ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Critère d'observation introuvable."
                    )
                );

        String filename =
            imageStorageService.store(file);

        registerUploadRollback(filename);

        Image image = new Image();

        image.setChemin(filename);
        image.setObservationCritere(observationCritere);

        return imageRepository.save(image);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(rollbackFor = IOException.class)
    public Image uploadPourCritere(
        MultipartFile file,
        Integer critereId
    ) throws IOException {

        Critere critere = critereRepository
            .findById(critereId)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Critère introuvable."
                )
            );

        String filename =
            imageStorageService.store(file);

        registerUploadRollback(filename);

        Image image = new Image();

        image.setChemin(filename);
        image.setCritere(critere);

        return imageRepository.save(image);
    }

    public List<Image> getImagesPourCritere(Integer critereId) {

        if (!critereRepository.existsById(critereId)) {
            throw new EntityNotFoundException(
                "Critère introuvable : " + critereId
            );
        }

        return imageRepository
            .findAllByCritere_IdOrderByIdAsc(critereId);
    }

    @PreAuthorize("hasRole('USER')")
    @Transactional
    public void delete(
        Integer id,
        Authentication authentication
    ) {

        Image image = findAuthorizedImage(
            id,
            authentication,
            true
        );

        String filename = image.getChemin();

        // Vérification du chemin avant suppression
        imageStorageService.resolveFilename(filename);

        imageRepository.delete(image);

        TransactionSynchronizationManager
            .registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {

                        try {
                            imageStorageService.delete(
                                filename
                            );
                        } catch (IOException |
                                RuntimeException e) {

                            log.error(
                                "Impossible de supprimer le fichier image",
                                e
                            );
                        }
                    }
                }
            );
    }

    private void registerUploadRollback(String filename) {

        TransactionSynchronizationManager
            .registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCompletion(int status) {

                        if (status == STATUS_ROLLED_BACK) {

                            try {
                                imageStorageService.delete(
                                    filename
                                );
                            } catch (IOException |
                                    RuntimeException e) {
                                log.error(
                                    "Échec du nettoyage d'une image",
                                    e
                                );
                            }
                        }
                    }
                }
            );
    }

    private Image findAuthorizedImage(
        Integer id,
        Authentication authentication,
        boolean modification
    ) {

        Image image = imageRepository
            .findById(id)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Image introuvable."
                )
            );

        // Image associée à un critère botanique
        if (
            image.getCritere() != null &&
            image.getObservationCritere() == null
        ) {

            if (modification) {

                boolean admin = authentication
                    .getAuthorities()
                    .stream()
                    .anyMatch(authority ->
                        authority.getAuthority()
                            .equals("ROLE_ADMIN")
                        ||
                        authority.getAuthority()
                            .equals("ROLE_SUPER_ADMIN")
                    );

                if (!admin) {
                    throw new AccessDeniedException(
                        "Action non autorisée."
                    );
                }
            }

            return image;
        }

        // Image associée à une observation personnelle
        if (
            image.getObservationCritere() != null &&
            image.getCritere() == null
        ) {

            return imageRepository
                .findByIdAndObservationCritereObservationSerieUserEmail(
                    id,
                    authentication.getName()
                )
                .orElseThrow(() ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Image introuvable."
                    )
                );
        }

        // Refus en cas d'association incohérente
        throw new ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "Image introuvable."
        );
    }

    @PreAuthorize("hasRole('USER')")
    @Transactional(readOnly = true)
    public Path loadAuthorizedImage(
        Integer id,
        Authentication authentication
    ) {

        Image image = findAuthorizedImage(
            id,
            authentication,
            false
        );

        return imageStorageService.load(
            image.getChemin()
        );
    }
}