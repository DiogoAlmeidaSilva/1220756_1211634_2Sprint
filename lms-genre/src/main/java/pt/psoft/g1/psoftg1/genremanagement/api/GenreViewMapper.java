package pt.psoft.g1.psoftg1.genremanagement.api;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreBookCountDTO;

import java.util.List;

@Mapper(componentModel = "spring")
public abstract class GenreViewMapper {

    @Mapping(target = "genre", source = "genre")
    public abstract GenreView toGenreView(Genre genre);

    public abstract List<GenreView> toGenreView(Iterable<Genre> genres);

    public GenreView mapStringToGenreView(String genre) {
        if (genre == null)
            return null;
        GenreView view = new GenreView();
        view.setGenre(genre);
        return view;
    }

    @Mapping(target = "genreView", source = "genre")
    public abstract GenreBookCountView toGenreBookCountView(GenreBookCountDTO dto);

    public abstract List<GenreBookCountView> toGenreBookCountView(List<GenreBookCountDTO> dtos);
}
