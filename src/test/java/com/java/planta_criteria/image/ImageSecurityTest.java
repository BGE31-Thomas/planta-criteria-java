package com.java.planta_criteria.image;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ImageSecurityTest {

    @TempDir
    Path uploadDirectory;

    private ImageStorageService imageStorageService;

    @BeforeEach
    void setUp() throws IOException {

        imageStorageService =
            new ImageStorageService(
                uploadDirectory.toString()
            );

        ReflectionTestUtils.setField(
            imageStorageService,
            "maxFileSize",
            10485760L
        );

        ReflectionTestUtils.setField(
            imageStorageService,
            "maxWidth",
            8000
        );

        ReflectionTestUtils.setField(
            imageStorageService,
            "maxHeight",
            8000
        );

        ReflectionTestUtils.setField(
            imageStorageService,
            "maxPixels",
            40000000L
        );

        ReflectionTestUtils.setField(
            imageStorageService,
            "outputSize",
            2000
        );
    }

    @Test
    void fichierVideDoitEtreRefuse() {

        MockMultipartFile file =
            new MockMultipartFile(
                "file",
                "image.png",
                "image/png",
                new byte[0]
            );

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> imageStorageService.store(file)
            );

        assertEquals(
            HttpStatus.BAD_REQUEST,
            exception.getStatusCode()
        );
    }

    @Test
    void fauxFichierJpegDoitEtreRefuse() {

        MockMultipartFile file =
            new MockMultipartFile(
                "file",
                "image.jpg",
                "image/jpeg",
                "Ceci n'est pas une image".getBytes(
                    java.nio.charset.StandardCharsets.UTF_8
                )
            );

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> imageStorageService.store(file)
            );

        assertEquals(
            HttpStatus.UNSUPPORTED_MEDIA_TYPE,
            exception.getStatusCode()
        );
    }

    @Test
    void fichierTropVolumineuxDoitEtreRefuse() {

        MockMultipartFile file =
            new MockMultipartFile(
                "file",
                "image.jpg",
                "image/jpeg",
                new byte[11000000]
            );

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> imageStorageService.store(file)
            );

        assertEquals(
            HttpStatus.PAYLOAD_TOO_LARGE,
            exception.getStatusCode()
        );
    }

    @Test
    void cheminExterieurDoitEtreRefuse() {

        assertThrows(
            ResponseStatusException.class,
            () -> imageStorageService.resolveFilename(
                "../secret.txt"
            )
        );
    }

    @Test
    void imagePngValideDoitEtreAcceptee()
        throws IOException {

        BufferedImage image = new BufferedImage(
            20,
            10,
            BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream output =
            new ByteArrayOutputStream();

        ImageIO.write(image, "png", output);

        MockMultipartFile file =
            new MockMultipartFile(
                "file",
                "image.png",
                "image/png",
                output.toByteArray()
            );

        String filename =
            imageStorageService.store(file);

        assertTrue(filename.endsWith(".png"));

        Path path = uploadDirectory.resolve(filename);

        assertTrue(Files.isRegularFile(path));

        assertNotNull(ImageIO.read(path.toFile()));
    }
}
