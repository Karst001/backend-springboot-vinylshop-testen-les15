package nl.novi.vinylshop.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.ServletException;
import jakarta.transaction.Transactional;
import nl.novi.vinylshop.dtos.album.AlbumRequestDTO;
import nl.novi.vinylshop.entities.*;
import nl.novi.vinylshop.repositories.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.result.MockMvcResultHandlers;

import java.util.ArrayList;
import java.util.HashSet;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Transactional      //used so after each test the database rolls back
class AlbumControllerIT {
    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    AlbumRepository albumRepository;

    @Autowired
    ArtistRepository artistRepository;

    @Autowired
    GenreRepository genreRepository;

    @Autowired
    PublisherRepository publisherRepository;

    @Autowired(required = false)
    StockRepository stockRepository;

    private GenreEntity genre;
    private PublisherEntity publisher;

    @BeforeEach
    void setup() {
        //clean tables, order does matter because of FK relations
        if (stockRepository != null) {
            stockRepository.deleteAll();
        }
        albumRepository.deleteAll();
        artistRepository.deleteAll();
        publisherRepository.deleteAll();
        genreRepository.deleteAll();

        genre = new GenreEntity();
        genre.setName("Jazz");      //required field
        genre = genreRepository.save(genre);

        publisher = new PublisherEntity();
        publisher.setName("Test Publisher"); //required field
        publisher = publisherRepository.save(publisher);
    }

    //helpers
    private AlbumEntity saveAlbum(String title, int year) {
        AlbumEntity album = new AlbumEntity();
        album.setTitle(title);
        album.setReleaseYear(year);
        album.setGenre(genre);
        album.setPublisher(publisher);
        album.setArtists(new HashSet<>());
        album.setStockItems(new ArrayList<>());
        return albumRepository.save(album);
    }

    private AlbumRequestDTO albumRequestDto(String title, int year, Long genreId, Long publisherId) {
        AlbumRequestDTO dto = new AlbumRequestDTO();
        dto.setTitle(title);
        dto.setReleaseYear(year);
        dto.setGenreId(genreId);
        dto.setPublisherId(publisherId);
        return dto;
    }


    @Test
    void findAllAlbums_returnsListOfDTOs() throws Exception {
        //arrange
        saveAlbum("Album A", 2000);
        saveAlbum("Album B", 2001);

        //act + assert combined, in mockMvc they live together
        mockMvc.perform(get("/albums").accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$", hasSize(2)))
            .andExpect(jsonPath("$[*].title", containsInAnyOrder("Album A", "Album B")))
            .andExpect(jsonPath("$[*].releaseYear", containsInAnyOrder(2000, 2001)))
            .andDo(MockMvcResultHandlers.print());
    }


    @Test
    void findAlbumById_returns200_andExtendedAlbumJson() throws Exception {
        //arrange
        AlbumEntity saved = saveAlbum("Find Me", 1999);

        //act + assert
        mockMvc.perform(get("/albums/{id}", saved.getId()).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.id").value(saved.getId()))
            .andExpect(jsonPath("$.title").value("Find Me"))
            .andExpect(jsonPath("$.releaseYear").value(1999))
            .andExpect(jsonPath("$.stock").isArray())
            .andDo(MockMvcResultHandlers.print());
    }


    @Test
    void createAlbum_returns201_andLocationHeader_andBody() throws Exception {
        //arrange
        AlbumRequestDTO req = albumRequestDto("Created", 2005, genre.getId(), publisher.getId());

        //act + assert
        mockMvc.perform(post("/albums")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(req))
            .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", containsString("/albums/")))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.id", notNullValue()))
            .andExpect(jsonPath("$.title").value("Created"))
            .andExpect(jsonPath("$.releaseYear").value(2005))
            .andExpect(jsonPath("$.genre", notNullValue()))
            .andExpect(jsonPath("$.publisher", notNullValue()))
            .andDo(MockMvcResultHandlers.print());
    }


    // to get to 100% coverage also test "if (albumModel.getGenreId() != null) { ... } else { albumEntity.setGenre(new GenreEntity()); }"
    @Test
    void createAlbum_whenPublisherIdIsNull_throwsServletException() throws Exception {
        AlbumRequestDTO request = albumRequestDto("No Publisher", 2005, genre.getId(), null);

        //act + assert
        assertThrows(ServletException.class, () ->
            mockMvc.perform(post("/albums")
               .contentType(MediaType.APPLICATION_JSON)
               .content(objectMapper.writeValueAsString(request))
               .accept(MediaType.APPLICATION_JSON))
               .andReturn()
        );
    }


    // to get to 100% coverage also test "if (albumModel.getPublisherId() != null) { ... } else { albumEntity.setPublisher(new PublisherEntity()); }"
    @Test
    void createAlbum_whenGenreIdIsNull_throwsServletException() throws Exception {
        AlbumRequestDTO request = albumRequestDto("No Genre", 2005, null, publisher.getId());

        //act + assert
        assertThrows(ServletException.class, () ->
            mockMvc.perform(post("/albums")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .accept(MediaType.APPLICATION_JSON))
                .andReturn()
        );
    }


    @Test
    void updateAlbum_returns200_andUpdatedBody() throws Exception {
        //arrange
        AlbumEntity saved = saveAlbum("Old", 2000);

        // Create a second publisher/genre to prove relations update
        GenreEntity newGenre = new GenreEntity();
        newGenre.setName("Jazz");   //required field
        newGenre = genreRepository.save(newGenre);

        PublisherEntity newPublisher = new PublisherEntity();
        newPublisher.setName("New Publisher");
        newPublisher = publisherRepository.save(newPublisher);

        AlbumRequestDTO updateReq = albumRequestDto("New Title", 2010, newGenre.getId(), newPublisher.getId());

        //act + assert
        mockMvc.perform(put("/albums/{id}", saved.getId())
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(updateReq))
            .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(saved.getId()))
            .andExpect(jsonPath("$.title").value("New Title"))
            .andExpect(jsonPath("$.releaseYear").value(2010))
            .andDo(MockMvcResultHandlers.print());
    }


    @Test
    void deleteAlbum_returns204_andRemovesAlbum() throws Exception {
        //arrange
        AlbumEntity saved = saveAlbum("To Delete", 2002);
        assertTrue(albumRepository.existsById(saved.getId()));

        //act
        mockMvc.perform(delete("/albums/{id}", saved.getId()))
            .andExpect(status().isNoContent());

        //assert
        assertFalse(albumRepository.existsById(saved.getId()));
    }


    @Test
    void linkArtist_returns200_andCreatesRelation() throws Exception {
        //arrange
        AlbumEntity album = saveAlbum("Link Album", 2003);

        //act
        ArtistEntity artist = new ArtistEntity();
        artist.setName("Artist 1");
        artist = artistRepository.save(artist);

        //assert
        mockMvc.perform(post("/albums/{albumId}/artists/{artistId}", album.getId(), artist.getId()))
            .andExpect(status().isOk());

        AlbumEntity refreshedAlbum = albumRepository.findById(album.getId()).orElseThrow();
        ArtistEntity finalArtist = artist;
        assertTrue(refreshedAlbum.getArtists().stream().anyMatch(a -> a.getId().equals(finalArtist.getId())));
    }


    @Test
    void unlinkArtist_returns200_andRemovesRelation() throws Exception {
        //arrange
        AlbumEntity album = saveAlbum("Unlink Album", 2004);

        //act
        ArtistEntity artist = new ArtistEntity();
        artist.setName("Artist X");
        artist = artistRepository.save(artist);

        //assert
        // link first (via endpoint)
        mockMvc.perform(post("/albums/{albumId}/artists/{artistId}", album.getId(), artist.getId()))
            .andExpect(status().isOk());

        // unlink
        mockMvc.perform(delete("/albums/{albumId}/artists/{artistId}", album.getId(), artist.getId()))
            .andExpect(status().isOk());

        AlbumEntity refreshedAlbum = albumRepository.findById(album.getId()).orElseThrow();
        ArtistEntity finalArtist = artist;
        assertTrue(refreshedAlbum.getArtists().stream().noneMatch(a -> a.getId().equals(finalArtist.getId())));
    }



    @Test
    void getAllAlbums_withStockParam_filtersCorrectly() throws Exception {
        //arrange
        AlbumEntity noStock = saveAlbum("No Stock", 1990);
        AlbumEntity withStock = saveAlbum("With Stock", 1991);

        //act
        StockEntity stock = new StockEntity();
        stock.setCondition("Mint");
        stock.setPrice(19.99);
        stock.setAlbum(withStock);
        stockRepository.save(stock);

        //assert
        // stock=true should contain only "With Stock"
        mockMvc.perform(get("/albums").param("stock", "true").accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].title", contains("With Stock")))
            .andExpect(jsonPath("$[*].title", not(hasItem("No Stock"))))
            .andDo(MockMvcResultHandlers.print());

        // stock=false should contain only "No Stock"
        mockMvc.perform(get("/albums").param("stock", "false").accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].title", contains("No Stock")))
            .andExpect(jsonPath("$[*].title", not(hasItem("With Stock"))));
    }
}