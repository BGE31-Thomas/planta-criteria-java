package com.java.planta_criteria.image;

import net.coobird.thumbnailator.Thumbnails;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.nio.file.StandardOpenOption;

import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;

@Service
public class ImageStorageService {

    private final Path uploadDirectory;

    @Value("${app.upload.max-file-size:10485760}")
    private long maxFileSize;

    @Value("${app.upload.max-width:8000}")
    private int maxWidth;

    @Value("${app.upload.max-height:8000}")
    private int maxHeight;

    @Value("${app.upload.max-pixels:40000000}")
    private long maxPixels;

    @Value("${app.upload.output-size:2000}")
    private int outputSize;

    public ImageStorageService(
        @Value("${app.upload.directory:./private-uploads}")
        String directory
    ) throws IOException {

        Path path = Path.of(directory)
            .toAbsolutePath()
            .normalize();

        Files.createDirectories(path);

        this.uploadDirectory = path.toRealPath();
    }

    public String store(MultipartFile file)
        throws IOException {

        validateFile(file);

        try (
            InputStream input = file.getInputStream();
            ImageInputStream imageInput =
                ImageIO.createImageInputStream(input)
        ) {

            if (imageInput == null) {
                throw invalidImage();
            }

            Iterator<ImageReader> readers =
                ImageIO.getImageReaders(imageInput);

            if (!readers.hasNext()) {
                throw invalidImage();
            }

            ImageReader reader = readers.next();

            try {
                reader.setInput(imageInput, true, true);

                String format = reader
                    .getFormatName()
                    .toLowerCase(Locale.ROOT);

                String extension = switch (format) {
                    case "jpeg", "jpg" -> "jpg";
                    case "png" -> "png";
                    default -> throw invalidImage();
                };

                // Vérification avant décodage complet
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);

                validateDimensions(width, height);

                BufferedImage image = reader.read(0);

                if (image == null) {
                    throw invalidImage();
                }

                String filename =
                    UUID.randomUUID() + "." + extension;

                Path destination =
                    resolveFilename(filename);

                boolean created = false;
                boolean completed = false;

                try {

                    try (
                        OutputStream output =
                            Files.newOutputStream(
                                destination,
                                StandardOpenOption.CREATE_NEW,
                                StandardOpenOption.WRITE
                            )
                    ) {

                        created = true;

                        Thumbnails.of(image)
                            .size(outputSize, outputSize)
                            .outputFormat(extension)
                            .outputQuality(0.90)
                            .toOutputStream(output);
                    }

                    completed = true;

                } finally {

                    image.flush();

                    if (created && !completed) {
                        Files.deleteIfExists(destination);
                    }
                }

                return filename;

            } finally {
                reader.dispose();
            }
        }
    }

    private void validateFile(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Le fichier est vide."
            );
        }

        if (file.getSize() > maxFileSize) {
            throw new ResponseStatusException(
                HttpStatus.CONTENT_TOO_LARGE,
                "Le fichier est trop volumineux."
            );
        }
    }

    private void validateDimensions(
        int width,
        int height
    ) {

        if (
            width <= 0 ||
            height <= 0 ||
            width > maxWidth ||
            height > maxHeight ||
            (long) width * height > maxPixels
        ) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Les dimensions de l'image sont trop importantes."
            );
        }
    }

    public Path resolveFilename(String filename) {

        if (
            filename == null ||
            !filename.matches(
                "[a-fA-F0-9]{8}-" +
                "[a-fA-F0-9]{4}-" +
                "[a-fA-F0-9]{4}-" +
                "[a-fA-F0-9]{4}-" +
                "[a-fA-F0-9]{12}\\.(jpg|jpeg|png)"
            )
        ) {
            throw invalidImage();
        }

        Path path = uploadDirectory
            .resolve(filename)
            .normalize();

        if (
            !path.startsWith(uploadDirectory) ||
            Files.isSymbolicLink(path)
        ) {
            throw invalidImage();
        }

        return path;
    }

    public void delete(String filename)
        throws IOException {

        Files.deleteIfExists(
            resolveFilename(filename)
        );
    }

    public Path load(String filename) {

        Path path = resolveFilename(filename);

        if (!Files.isRegularFile(
            path,
            LinkOption.NOFOLLOW_LINKS
        )) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Image introuvable."
            );
        }

        return path;
    }

    private ResponseStatusException invalidImage() {

        return new ResponseStatusException(
            HttpStatus.UNSUPPORTED_MEDIA_TYPE,
            "Le format de l'image est invalide ou non autorisé."
        );
    }
}
