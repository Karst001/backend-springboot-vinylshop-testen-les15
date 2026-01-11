package nl.novi.vinylshop.mappers;


import nl.novi.vinylshop.dtos.album.AlbumExtendedResponseDTO;
import nl.novi.vinylshop.entities.AlbumEntity;
import org.springframework.stereotype.Component;


@Component
public class AlbumExtendedDTOMapper extends AlbumDTOMapper {

    private final StockDTOMapper stockDTOMapper;

    public AlbumExtendedDTOMapper(PublisherDTOMapper publisherDtoMapper , StockDTOMapper stockDTOMapper, GenreDTOMapper genreDTOMapper) {
        super(publisherDtoMapper,genreDTOMapper);
        this.stockDTOMapper = stockDTOMapper;
    }

//    @Override
//    public AlbumExtendedResponseDTO mapToDto(AlbumEntity model) {
//        AlbumExtendedResponseDTO result = (AlbumExtendedResponseDTO) super.mapToDto(model);
//        result.setStock(stockDTOMapper.mapToDto(model.getStockItems()));
//        return result;
//    }

    //changed above code as i received a ClassCastException: AlbumResponseDTO cannot be cast to AlbumExtendedResponseDTO
    //error when running test #2
    //super.mapToDto(model) returns an AlbumResponseDTO, not an AlbumExtendedResponseDTO, so the cast collides
    @Override
    public AlbumExtendedResponseDTO mapToDto(AlbumEntity model) {
        AlbumExtendedResponseDTO result = super.mapToDto(model, new AlbumExtendedResponseDTO());
        result.setStock(stockDTOMapper.mapToDto(model.getStockItems()));
        return result;
    }
}
