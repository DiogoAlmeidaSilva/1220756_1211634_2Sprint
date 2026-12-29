package pt.psoft.g1.psoftg1.authormanagement.api;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import pt.psoft.g1.psoftg1.authormanagement.model.Author;
import pt.psoft.g1.psoftg1.shared.api.MapperInterface;

@Mapper(componentModel = "spring")
public abstract class AuthorViewAMQPMapper extends MapperInterface {

    @Mapping(target = "photo", ignore = true)
    @Mapping(target = "modifiedAt", source = "changeStamp.modifiedAt")
    @Mapping(target = "modifiedBy", source = "changeStamp.modifiedBy")
    public abstract AuthorViewAMQP toAuthorViewAMQP(Author author);
}
