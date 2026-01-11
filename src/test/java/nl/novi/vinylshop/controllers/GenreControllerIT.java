package nl.novi.vinylshop.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import nl.novi.vinylshop.dtos.genre.GenreRequestDTO;
import nl.novi.vinylshop.entities.GenreEntity;
import nl.novi.vinylshop.repositories.AlbumRepository;
import nl.novi.vinylshop.repositories.GenreRepository;
import nl.novi.vinylshop.repositories.StockRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
class GenreControllerIT {
    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    StockRepository stockRepository;

    @Autowired
    GenreRepository genreRepository;

    @Autowired
    AlbumRepository albumRepository;

    @BeforeEach
    void setup() {
        stockRepository.deleteAll(); // delete stock
        albumRepository.deleteAll(); // delete children
        genreRepository.deleteAll(); //delete parent
    }

    //helpers
    private GenreEntity saveGenre(String name, String description) {
        GenreEntity g = new GenreEntity();
        g.setName(name);
        g.setDescription(description);
        return genreRepository.save(g);
    }

    private GenreRequestDTO genreRequestDto(String name, String description) {
        GenreRequestDTO dto = new GenreRequestDTO();
        dto.setName(name);
        dto.setDescription(description);
        return dto;
    }


    @Test
    void getGenreById_returns200_andCorrectJsonBody() throws Exception {
        //arrange
        GenreEntity saved = saveGenre("Rock", "Guitars and drums");

        //act + assert
        mockMvc.perform(get("/genres/{id}", saved.getId()).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.id").value(saved.getId()))
            .andExpect(jsonPath("$.name").value("Rock"))
            .andExpect(jsonPath("$.description").value("Guitars and drums"));
    }


    @Test
    void getGenreById_whenNotFound_returns404() throws Exception {
        //arrange
        long nonExistingId = 999L;

        //act and assert
        mockMvc.perform(get("/genres/{id}", nonExistingId).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNotFound());
    }


    @Test
    void getAllGenres_returns200_andList() throws Exception {
        //arrange
        saveGenre("Rock", "Guitars");
        saveGenre("Jazz", "Improvisation");

        //act + assert
        mockMvc.perform(get("/genres").accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(2)))
            .andExpect(jsonPath("$[*].name", containsInAnyOrder("Rock", "Jazz")));
    }

    @Test
    void createGenre_returns201_locationHeader_andBody() throws Exception {
        //arrange
        GenreRequestDTO request = genreRequestDto("Hip-Hop", "Rap and rappid beats");

        //act + assert
        mockMvc.perform(post("/genres")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request))
            .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", containsString("/genres/")))
            .andExpect(jsonPath("$.id", notNullValue()))
            .andExpect(jsonPath("$.name").value("Hip-Hop"))
            .andExpect(jsonPath("$.description").value("Rap and rappid beats"));
    }


    @Test
    void createGenre_whenNameBlank_returns400() throws Exception {
        //arrange
        GenreRequestDTO request = genreRequestDto("", "No name");

        // act + assert
        mockMvc.perform(post("/genres")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request))
            .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isBadRequest());
    }


    @Test
    void createGenre_whenNameTooShort_returns400() throws Exception {
        //arrange
        GenreRequestDTO request = genreRequestDto("A", "Too short");

        // act + assert
        mockMvc.perform(post("/genres")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request))
            .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isBadRequest());
    }


    @Test
    void updateGenre_returns200_andUpdatedBody() throws Exception {
        // arrange
        GenreEntity saved = saveGenre("Rock", "Old desc");
        GenreRequestDTO updated = genreRequestDto("Rock", "Updated desc");

        // act + assert
        mockMvc.perform(put("/genres/{id}", saved.getId())
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(updated))
            .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(saved.getId()))
            .andExpect(jsonPath("$.name").value("Rock"))
            .andExpect(jsonPath("$.description").value("Updated desc"));
    }

    @Test
    void updateGenre_whenNotFound_returns404() throws Exception {
        // arrange
        GenreRequestDTO updated = genreRequestDto("DoesNotExist", "Updated");

        // act + assert
        mockMvc.perform(put("/genres/{id}", 999L)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(updated))
            .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNotFound());
    }


    @Test
    void updateGenre_whenInvalid_returns400() throws Exception {
        // arrange
        GenreEntity saved = saveGenre("Rock", "Old desc");
        GenreRequestDTO updated = genreRequestDto("", "Invalid"); // violates @NotBlank/@Size

        // act + assert
        mockMvc.perform(put("/genres/{id}", saved.getId())
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(updated))
            .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isBadRequest());
    }


    @Test
    void deleteGenre_returns204_andRemovesRow() throws Exception {
        // arrange
        GenreEntity saved = saveGenre("Rock", "To delete");

        // act
        mockMvc.perform(delete("/genres/{id}", saved.getId()))
            .andExpect(status().isNoContent());

        // assert
        assertFalse(genreRepository.existsById(saved.getId()));
    }


    @Test
    void deleteGenre_whenNotFound_returns204() throws Exception {
        //arrange
        long nonExistingId = 999L;

        //act and assert
        mockMvc.perform(delete("/genres/{id}", nonExistingId))
            .andExpect(status().isNoContent());
    }
}