package pt.psoft.g1.psoftg1.readermanagement.api;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.shared.api.MapperInterface;

import java.util.ArrayList;
import java.util.List;

@Mapper(componentModel = "spring")
public abstract class ReaderViewMapper extends MapperInterface {

    @Mapping(target = "fullName", source = "name")
    @Mapping(target = "email", source = "username")
    @Mapping(target = "birthDate", source = "birthDate.birthDate")
    @Mapping(target = "phoneNumber", source = "phoneNumber")
    @Mapping(target = "gdprConsent", source = "gdprConsent")
    @Mapping(target = "readerNumber", source = "readerNumber")
    @Mapping(target = "photo", expression = "java(generatePhotoUrl(readerDetails))")
    @Mapping(target = "interestList", expression = "java(mapInterestList(readerDetails.getInterestList()))")
    @Mapping(target = "membershipStatus", source = "membership.status")
    @Mapping(target = "closureRefusal", source = "membership.closureRefusal")
    public abstract ReaderView toReaderView(ReaderDetails readerDetails);

    protected String generatePhotoUrl(ReaderDetails readerDetails) {
        String readerNumber = readerDetails.getReaderNumber();
        String[] readerNumberSplit = readerNumber.split("/");
        int year = Integer.parseInt(readerNumberSplit[0]);
        long seq = Long.parseLong(readerNumberSplit[1]);
        return ServletUriComponentsBuilder.fromCurrentContextPath().path("/api/readers/{year}/{seq}/photo").buildAndExpand(year,seq).toUri().toString();
    }

    protected List<String> mapInterestList(List<Genre> interestList) {
        List<String> stringInterestList = new ArrayList<>();

        if(interestList == null || interestList.isEmpty()) {
            return stringInterestList;
        }

        for(Genre genre : interestList) {
            stringInterestList.add(genre.getGenre());
        }

        return stringInterestList;
    }
}
