package nl.novi.vinylshop.services;

import jakarta.persistence.EntityNotFoundException;
import nl.novi.vinylshop.dtos.album.AlbumExtendedResponseDTO;
import nl.novi.vinylshop.dtos.album.AlbumRequestDTO;
import nl.novi.vinylshop.dtos.album.AlbumResponseDTO;
import nl.novi.vinylshop.entities.*;
import nl.novi.vinylshop.mappers.AlbumDTOMapper;
import nl.novi.vinylshop.mappers.AlbumExtendedDTOMapper;
import nl.novi.vinylshop.mappers.GenreDTOMapper;
import nl.novi.vinylshop.mappers.PublisherDTOMapper;
import nl.novi.vinylshop.repositories.AlbumRepository;
import nl.novi.vinylshop.repositories.ArtistRepository;
import nl.novi.vinylshop.repositories.GenreRepository;
import nl.novi.vinylshop.repositories.PublisherRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AlbumServiceTest {
    @Mock
    AlbumRepository albumRepository;

    @Mock
    ArtistRepository artistRepository;

    @Mock
    PublisherRepository publisherRepository;

    @Mock
    GenreRepository genreRepository;

    @Mock AlbumExtendedDTOMapper albumExtendedDTOMapper;

    private AlbumDTOMapper albumDTOMapper;
    private AlbumService albumService;
    private AlbumEntity album;
    private AlbumRequestDTO request;
    private PublisherEntity publisher;
    private GenreEntity genre;

    @BeforeEach
    void setup() {
        PublisherDTOMapper publisherDTOMapper = new PublisherDTOMapper();
        GenreDTOMapper genreDTOMapper = new GenreDTOMapper();
        albumDTOMapper = new AlbumDTOMapper(publisherDTOMapper, genreDTOMapper);

        albumService = new AlbumService(
                albumRepository,
                artistRepository,
                albumDTOMapper,
                albumExtendedDTOMapper,
                publisherRepository,
                genreRepository
        );

        publisher = new PublisherEntity();
        publisher.setId(10L);
        publisher.setName("Pub");

        genre = new GenreEntity();
        genre.setId(20L);
        genre.setName("Jazz");

        album = new AlbumEntity();
        album.setId(1L);
        album.setTitle("Old");
        album.setReleaseYear(2000);
        album.setPublisher(publisher);
        album.setGenre(genre);
        album.setStockItems(new ArrayList<>());
        album.setArtists(new HashSet<>());

        request = new AlbumRequestDTO();
        request.setTitle("New");
        request.setReleaseYear(2020);
        request.setPublisherId(10L);
        request.setGenreId(20L);
    }


    @Test
    void findAllAlbums_returnsMappedDtos() {
        //arrange
        AlbumEntity a = new AlbumEntity();
        a.setId(1L);
        a.setTitle("A");
        a.setReleaseYear(2000);

        AlbumEntity b = new AlbumEntity();
        b.setId(2L);
        b.setTitle("B");
        b.setReleaseYear(2001);

        //act
        when(albumRepository.findAll()).thenReturn(List.of(a, b));

        List<AlbumResponseDTO> result = albumService.findAllAlbums();

        //assert
        assertEquals(2, result.size());
        assertEquals("A", result.get(0).getTitle());
        assertEquals(2000, result.get(0).getReleaseYear());
        assertEquals("B", result.get(1).getTitle());
        assertEquals(2001, result.get(1).getReleaseYear());

        verify(albumRepository).findAll();
        verifyNoInteractions(albumExtendedDTOMapper, artistRepository, publisherRepository, genreRepository);
    }


    @Test
    void findAlbumById_whenFound_returnsExtendedDto() {
        //arrange
        AlbumExtendedResponseDTO extended = new AlbumExtendedResponseDTO();

        //act
        when(albumRepository.findById(1L)).thenReturn(Optional.of(album));
        when(albumExtendedDTOMapper.mapToDto(album)).thenReturn(extended);

        AlbumExtendedResponseDTO result = albumService.findAlbumById(1L);

        //assert
        assertSame(extended, result);
        verify(albumRepository).findById(1L);
        verify(albumExtendedDTOMapper).mapToDto(album);
    }


    @Test
    void findAlbumById_whenNotFound_throwsEntityNotFoundException() {
        //arrange
        Long id = 999L;

        //act
        when(albumRepository.findById(id)).thenReturn(Optional.empty());

        EntityNotFoundException ex = assertThrows(EntityNotFoundException.class,
                () -> albumService.findAlbumById(id)
        );

        //assert
        assertTrue(ex.getMessage().contains("Album 999 not found"));
        verify(albumRepository).findById(id);
        verifyNoInteractions(albumExtendedDTOMapper);
    }


    @Test
    void createAlbum_withGenreAndPublisherIds_setsRelations_andSaves() {
        //arrange and act
        when(genreRepository.findById(20L)).thenReturn(Optional.of(genre));
        when(publisherRepository.findById(10L)).thenReturn(Optional.of(publisher));
        when(albumRepository.save(any(AlbumEntity.class))).thenAnswer(inv -> {
            AlbumEntity toSave = inv.getArgument(0);
            toSave.setId(123L); // simulate DB assigning id
            return toSave;
        });

        AlbumResponseDTO dto = albumService.createAlbum(request);

        //assert
        assertNotNull(dto);
        assertEquals(123L, dto.getId());
        assertEquals("New", dto.getTitle());
        assertEquals(2020, dto.getReleaseYear());

        verify(genreRepository).findById(20L);
        verify(publisherRepository).findById(10L);
        verify(albumRepository).save(any(AlbumEntity.class));
    }


    @Test
    void createAlbum_whenGenreIdNull_setsNewGenreEntity_andDoesNotQueryGenreRepo() {
        //arrange
        request.setGenreId(null);

        //act
        when(publisherRepository.findById(10L)).thenReturn(Optional.of(publisher));
        when(albumRepository.save(any(AlbumEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        albumService.createAlbum(request);

        ArgumentCaptor<AlbumEntity> captor = ArgumentCaptor.forClass(AlbumEntity.class);
        verify(albumRepository).save(captor.capture());
        AlbumEntity saved = captor.getValue();

        //assert
        assertNotNull(saved.getGenre());
        verify(genreRepository, never()).findById(anyLong());
        verify(publisherRepository).findById(10L);
    }


    @Test
    void createAlbum_whenPublisherIdNull_setsNewPublisherEntity_andDoesNotQueryPublisherRepo() {
        //arrange
        request.setPublisherId(null);

        //act
        when(genreRepository.findById(20L)).thenReturn(Optional.of(genre));
        when(albumRepository.save(any(AlbumEntity.class))).thenAnswer(inv -> {
            AlbumEntity a = inv.getArgument(0);
            if (a.getPublisher() != null && a.getPublisher().getId() == null) {
                a.getPublisher().setId(999L);
            }
            return a;
        });

        albumService.createAlbum(request);

        ArgumentCaptor<AlbumEntity> captor = ArgumentCaptor.forClass(AlbumEntity.class);
        verify(albumRepository).save(captor.capture());
        AlbumEntity saved = captor.getValue();

        //assert
        assertNotNull(saved.getPublisher());
        verify(publisherRepository, never()).findById(anyLong());
        verify(genreRepository).findById(20L);
    }


    @Test
    void createAlbum_whenGenreNotFound_throwsEntityNotFoundException() {
        //arrange
        Long id = 20L;

        //act
        when(genreRepository.findById(id)).thenReturn(Optional.empty());

        EntityNotFoundException ex = assertThrows(EntityNotFoundException.class,
                () -> albumService.createAlbum(request)
        );

        //assert
        assertTrue(ex.getMessage().contains("genre 20 not found"));
        verify(genreRepository).findById(id);
        verify(albumRepository, never()).save(any());
    }


    @Test
    void updateAlbum_whenFound_updatesFields_setsRelations_andSaves() {
        //arrange and act
        when(albumRepository.findById(1L)).thenReturn(Optional.of(album));
        when(publisherRepository.findById(10L)).thenReturn(Optional.of(publisher));
        when(genreRepository.findById(20L)).thenReturn(Optional.of(genre));
        when(albumRepository.save(any(AlbumEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        AlbumResponseDTO dto = albumService.updateAlbum(1L, request);

        //assert
        assertNotNull(dto);
        assertEquals("New", album.getTitle());
        assertEquals(2020, album.getReleaseYear());
        assertSame(publisher, album.getPublisher());
        assertSame(genre, album.getGenre());

        verify(albumRepository).findById(1L);
        verify(publisherRepository).findById(10L);
        verify(genreRepository).findById(20L);
        verify(albumRepository).save(album);
    }


    @Test
    void updateAlbum_whenAlbumNotFound_throwsEntityNotFoundException() {
        //arrange
        long id = 999L;

        //act
        when(albumRepository.findById(id)).thenReturn(Optional.empty());

        EntityNotFoundException ex = assertThrows(EntityNotFoundException.class,
                () -> albumService.updateAlbum(id, request)
        );

        //assert
        assertTrue(ex.getMessage().contains("Album 999 not found"));
        verify(albumRepository).findById(id);
        verify(albumRepository, never()).save(any());
    }


    @Test
    void deleteAlbum_whenNoStock_deletesById() {
        //arrange
        album.setStockItems(new ArrayList<>());

        //act
        when(albumRepository.findById(1L)).thenReturn(Optional.of(album));

        albumService.deleteAlbum(1L);

        //assert
        verify(albumRepository).deleteById(1L);
    }


    @Test
    void deleteAlbum_whenHasStock_doesNotDelete() {
        //arrange
        album.setStockItems(List.of(new StockEntity()));

        //act
        when(albumRepository.findById(1L)).thenReturn(Optional.of(album));

        albumService.deleteAlbum(1L);

        //assert
        verify(albumRepository, never()).deleteById(anyLong());
    }


    @Test
    void linkArtist_whenFound_addsRelationOnBothSides_andSaves() {
        //arrange
        ArtistEntity artist = new ArtistEntity();
        artist.setId(5L);
        artist.setAlbums(new HashSet<>());

        //act
        when(albumRepository.findById(1L)).thenReturn(Optional.of(album));
        when(artistRepository.findById(5L)).thenReturn(Optional.of(artist));
        when(albumRepository.save(any(AlbumEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        albumService.linkArtist(1L, 5L);

        //assert
        assertTrue(album.getArtists().contains(artist));
        assertTrue(artist.getAlbums().contains(album));
        verify(albumRepository).save(album);
    }


    @Test
    void unlinkArtist_whenFound_removesRelationOnBothSides_andSaves() {
        //arrange
        ArtistEntity artist = new ArtistEntity();
        artist.setId(5L);
        artist.setAlbums(new HashSet<>());

        album.getArtists().add(artist);
        artist.getAlbums().add(album);

        //act
        when(albumRepository.findById(1L)).thenReturn(Optional.of(album));
        when(artistRepository.findById(5L)).thenReturn(Optional.of(artist));
        when(albumRepository.save(any(AlbumEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        albumService.unlinkArtist(1L, 5L);

        //assert
        assertFalse(album.getArtists().contains(artist));
        assertFalse(artist.getAlbums().contains(album));
        verify(albumRepository).save(album);
    }


    @Test
    void getAlbumsWithStock_true_usesNotEmptyRepoMethod() {
        //arrange
        AlbumEntity a = new AlbumEntity();
        a.setId(1L);
        a.setTitle("WithStock");
        a.setReleaseYear(2001);

        //act
        when(albumRepository.findByStockItemsNotEmpty()).thenReturn(List.of(a));

        List<AlbumResponseDTO> result = albumService.getAlbumsWithStock(true);

        //assert
        assertEquals(1, result.size());
        assertEquals("WithStock", result.get(0).getTitle());

        verify(albumRepository).findByStockItemsNotEmpty();
        verify(albumRepository, never()).findByStockItemsEmpty();
    }


    @Test
    void getAlbumsWithStock_false_usesEmptyRepoMethod() {
        //arrange
        AlbumEntity a = new AlbumEntity();
        a.setId(1L);
        a.setTitle("NoStock");
        a.setReleaseYear(2002);

        //act
        when(albumRepository.findByStockItemsEmpty()).thenReturn(List.of(a));

        List<AlbumResponseDTO> result = albumService.getAlbumsWithStock(false);

        //assert
        assertEquals(1, result.size());
        assertEquals("NoStock", result.get(0).getTitle());

        verify(albumRepository).findByStockItemsEmpty();
        verify(albumRepository, never()).findByStockItemsNotEmpty();
    }
}

