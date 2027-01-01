package pt.psoft.g1.psoftg1.lendingmanagement.api;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import pt.psoft.g1.psoftg1.lendingmanagement.model.LendingReadModel;
import pt.psoft.g1.psoftg1.shared.api.MapperInterface;

import java.util.List;

@Mapper(componentModel = "spring")
public abstract class LendingViewMapper extends MapperInterface {

    @Mapping(target = "bookTitle", source = "book.title")
    @Mapping(target = "_links.self", source = "lendingNumber", qualifiedByName = "lendingLink")
    @Mapping(target = "_links.book", source = "book.isbn", qualifiedByName = "bookLink")
    @Mapping(target = "_links.reader", source = "reader.readerNumber", qualifiedByName = "readerLink")
    public abstract LendingView toLendingView(LendingReadModel lending);

    public abstract List<LendingView> toLendingView(List<LendingReadModel> lendings);

    public abstract LendingsAverageDurationView toLendingsAverageDurationView(Double lendingsAverageDuration);
}
