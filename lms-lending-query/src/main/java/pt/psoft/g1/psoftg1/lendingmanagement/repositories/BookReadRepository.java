package pt.psoft.g1.psoftg1.lendingmanagement.repositories;

import org.springframework.data.repository.CrudRepository;
import pt.psoft.g1.psoftg1.lendingmanagement.model.BookReadModel;

public interface BookReadRepository extends CrudRepository<BookReadModel, String> {
}
