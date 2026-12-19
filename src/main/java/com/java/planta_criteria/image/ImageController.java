package com.java.planta_criteria.image;

import org.springframework.core.io.UrlResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.java.planta_criteria.image.dto.ImageDto;

import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;

import java.nio.file.Files;
import java.nio.file.Path;

@RestController
@RequestMapping("/api/images/upload")
public class ImageController {

    private final ImageService imageService;
    private final ImageMapper imageMapper;

    public ImageController(
        ImageService imageService,
        ImageMapper imageMapper
    ) {
        this.imageService = imageService;
        this.imageMapper = imageMapper;
    }

    @PostMapping(
        value = "/critere/{critereId}",
        consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(rollbackFor = IOException.class)
    public ResponseEntity<ImageDto> uploadPourCritere(
            @PathVariable Integer critereId,
            @RequestParam("file") MultipartFile file
    ) throws IOException {

        Image image = imageService.uploadPourCritere(
            file,
            critereId
        );

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(imageMapper.toSearchDto(image));
    }

    @GetMapping("/critere/{critereId}")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<List<ImageDto>> getImagesPourCritere(
            @PathVariable Integer critereId
    ) {
        List<ImageDto> images = imageService
            .getImagesPourCritere(critereId)
            .stream()
            .map(imageMapper::toSearchDto)
            .toList();

        return ResponseEntity.ok(images);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<Void> delete(
        @PathVariable Integer id,
        Authentication authentication
    ) {

        imageService.delete(
            id,
            authentication
        );

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/content")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<Resource> getImage(
        @PathVariable Integer id,
        Authentication authentication
    ) throws IOException {

        Path path = imageService.loadAuthorizedImage(
            id,
            authentication
        );

        Resource resource = new UrlResource(
            path.toUri()
        );

        String filename = path
            .getFileName()
            .toString();

        MediaType mediaType =
            filename.endsWith(".png")
                ? MediaType.IMAGE_PNG
                : MediaType.IMAGE_JPEG;

        return ResponseEntity.ok()
            .contentType(mediaType)
            .contentLength(Files.size(path))
            .cacheControl(CacheControl.noStore())
            .header(
                "X-Content-Type-Options",
                "nosniff"
            )
            .body(resource);
    }
}
