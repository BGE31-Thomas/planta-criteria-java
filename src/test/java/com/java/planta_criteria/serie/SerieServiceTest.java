package com.java.planta_criteria.serie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
public class SerieServiceTest {

    @Mock
    private SerieRepository serieRepository;

    @InjectMocks
    private SerieService serieService;

    @Mock
    private SerieMapper serieMapper;

    @Test
    void slugIncorrectDoitRetourner400() {

        String email = "utilisateur@example.com";

        Serie serie = new Serie();
        serie.setIntitule("Ma collection");

        when(serieRepository.findByIdAndUserEmail(1, email))
            .thenReturn(Optional.of(serie));

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> serieService.findById(
                    1,
                    "slug-incorrect",
                    email
                )
            );

        assertEquals(
            HttpStatus.BAD_REQUEST,
            exception.getStatusCode()
        );

        verifyNoInteractions(serieMapper);
    }

}
