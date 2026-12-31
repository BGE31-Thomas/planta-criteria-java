package com.java.planta_criteria.image;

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
import com.java.planta_criteria.user.UserRepository;
import com.java.planta_criteria.user.Users;

import jakarta.persistence.EntityNotFoundException;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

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
    private final UserRepository userRepository;

    @Value("${app.upload.dir}")
    private String uploadDir;

   public ImageService(
        ObservationCritereRepository observationCritereRepository,
        CritereRepository critereRepository,
        ImageRepository imageRepository,
        ImageStorageService imageStorageService,
        UserRepository userRepository
    ) {
        this.observationCritereRepository = observationCritereRepository;
        this.critereRepository = critereRepository;
        this.imageRepository = imageRepository;
        this.imageStorageService = imageStorageService;
        this.userRepository = userRepository;
    }

    @PreAuthorize("isAuthenticated()")
    @Transactional(rollbackFor = IOException.class)
    public Image uploadPourObservationCritere(
        MultipartFile file,
        Integer observationCritereId,
        Authentication authentication
    ) throws IOException {

        String userEmail = authentication.getName();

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

        Users uploader = findUploader(userEmail);

        String filename =
            imageStorageService.store(file);

        registerUploadRollback(filename);

        Image image = new Image();

        image.setChemin(filename);
        image.setObservationCritere(observationCritere);
        image.setUploadedBy(uploader);

        return imageRepository.save(image);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @Transactional(rollbackFor = IOException.class)
    public Image uploadPourCritere(
        MultipartFile file,
        Integer critereId,
        Authentication authentication
    ) throws IOException {

        Users uploader = findUploader(
            authentication.getName()
        );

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
        image.setAuteur(uploader.getNom());
        image.setUploadedBy(uploader);

        return imageRepository.save(image);
    }

    @Transactional(readOnly = true)
    public List<Image> getImagesPourCritere(Integer critereId) {

        if (!critereRepository.existsById(critereId)) {

            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Critère introuvable."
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

        boolean botanique =
            image.getCritere() != null
            && image.getObservationCritere() == null;

        boolean observation =
            image.getObservationCritere() != null
            && image.getCritere() == null;

        // Refus des associations incohérentes
        if (!botanique && !observation) {

            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Image introuvable."
            );
        }

        // Droit de consultation et de modération
        // du super-administrateur
        if (isSuperAdmin(authentication)) {
            return image;
        }

        // Images botaniques
        if (botanique) {

            // Tous les utilisateurs authentifiés
            // peuvent consulter ces images
            if (!modification) {
                return image;
            }

            // Seul l'administrateur déposant
            // peut supprimer son image
            if (
                isAdmin(authentication)
                && isUploader(image, authentication)
            ) {
                return image;
            }

            throw new AccessDeniedException(
                "Action non autorisée."
            );
        }

        // Images privées d'observation
        if (isUploader(image, authentication)) {
            return image;
        }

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

    private Users findUploader(String email) {

        return userRepository.findByEmail(email)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Utilisateur introuvable."
                )
            );
    }

    private boolean isSuperAdmin(
        Authentication authentication
    ) {
        return authentication.getAuthorities()
            .stream()
            .anyMatch(authority ->
                "ROLE_SUPER_ADMIN".equals(
                    authority.getAuthority()
                )
            );
    }

    private boolean isAdmin(
        Authentication authentication
    ) {
        return authentication.getAuthorities()
            .stream()
            .anyMatch(authority ->
                "ROLE_ADMIN".equals(
                    authority.getAuthority()
                )
            );
    }

    private boolean isUploader(
        Image image,
        Authentication authentication
    ) {
        return image.getUploadedBy() != null
            && Objects.equals(
                image.getUploadedBy().getEmail(),
                authentication.getName()
            );
    }
}