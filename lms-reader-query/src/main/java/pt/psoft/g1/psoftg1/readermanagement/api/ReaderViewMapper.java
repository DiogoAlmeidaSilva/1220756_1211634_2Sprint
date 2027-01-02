package pt.psoft.g1.psoftg1.readermanagement.api;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pt.psoft.g1.psoftg1.readermanagement.model.Reader;

import java.util.List;

@Component
public class ReaderViewMapper {

    public ReaderView toReaderView(Reader reader) {
        return fill(new ReaderView(), reader);
    }

    public ReaderQuoteView toReaderQuoteView(Reader reader, String quote) {
        final ReaderQuoteView view = fill(new ReaderQuoteView(), reader);
        view.setQuote(quote);
        return view;
    }

    public List<ReaderView> toReaderView(List<Reader> readers) {
        return readers.stream().map(this::toReaderView).toList();
    }

    private static <T extends ReaderView> T fill(T view, Reader reader) {
        view.setReaderNumber(reader.getReaderNumber());
        view.setEmail(reader.getUsername());
        view.setFullName(reader.getFullName());
        view.setBirthDate(reader.getBirthDate().toString());
        view.setPhoneNumber(reader.getPhoneNumber());
        view.setPhoto(ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/readers/" + reader.getReaderNumber() + "/photo").toUriString());
        view.setGdprConsent(reader.isGdprConsent());
        view.setMarketingConsent(reader.isMarketingConsent());
        view.setThirdPartySharingConsent(reader.isThirdPartySharingConsent());
        view.setInterestList(reader.getInterestList());
        view.setMembershipStatus(reader.getMembershipStatus());
        view.setClosureRefusal(reader.getClosureRefusal());
        return view;
    }
}
