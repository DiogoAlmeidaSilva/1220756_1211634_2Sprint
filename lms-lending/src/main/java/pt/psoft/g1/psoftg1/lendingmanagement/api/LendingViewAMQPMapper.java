package pt.psoft.g1.psoftg1.lendingmanagement.api;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import pt.psoft.g1.psoftg1.lendingmanagement.model.Lending;

@Mapper(componentModel = "spring")
public interface LendingViewAMQPMapper {

    @Mapping(target = "isbn", source = "book.isbn")
    @Mapping(target = "bookTitle", source = "book.title")
    @Mapping(target = "readerNumber", source = "readerDetails.readerNumber")
    @Mapping(target = "readerUsername", source = "readerDetails.username")
    @Mapping(target = "modifiedAt", source = "changeStamp.modifiedAt")
    @Mapping(target = "modifiedBy", source = "changeStamp.modifiedBy")
    LendingViewAMQP toLendingViewAMQP(Lending lending);
}
