package pt.psoft.g1.psoftg1.readermanagement.model;

import jakarta.annotation.Nullable;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import pt.psoft.g1.psoftg1.exceptions.ConflictException;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.readermanagement.services.UpdateReaderRequest;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.shared.model.EntityWithPhoto;
import pt.psoft.g1.psoftg1.shared.model.Name;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "READER_DETAILS")
public class ReaderDetails extends EntityWithPhoto {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long pk;

    @Getter
    @Column(nullable = false)
    private String username;

    @Embedded
    private Name name;

    private ReaderNumber readerNumber;

    @Embedded
    @Getter
    private BirthDate birthDate;

    @Embedded
    private PhoneNumber phoneNumber;

    @Setter
    @Getter
    @Basic
    private boolean gdprConsent;

    @Setter
    @Basic
    @Getter
    private boolean marketingConsent;

    @Setter
    @Basic
    @Getter
    private boolean thirdPartySharingConsent;

    @Version
    @Column(name = "VERSION")
    private Long lockVersion;

    /**
     * Id of the login account requested to lms-authN+users-command, or null once it exists. Until then, this reader is
     * only known by the replica that created it.
     */
    @Getter
    private Long pendingAccountId;

    @Getter
    @Setter
    @ManyToMany
    private List<Genre> interestList;

    public ReaderDetails(ReaderNumber readerNumber, String username, String name, String birthDate, String phoneNumber, boolean gdpr, boolean marketing, boolean thirdParty, String photoURI, List<Genre> interestList) {
        if(username == null || phoneNumber == null) {
            throw new IllegalArgumentException("Provided argument resolves to null object");
        }

        if(!gdpr) {
            throw new IllegalArgumentException("Readers must agree with the GDPR rules");
        }

        this.username = username;
        setName(name);
        setReaderNumber(readerNumber);
        setPhoneNumber(new PhoneNumber(phoneNumber));
        setBirthDate(new BirthDate(birthDate));
        //By the client specifications, gdpr can only have the value of true. A setter will be created anyways in case we have accept no gdpr consent later on the project
        setGdprConsent(true);

        setPhotoInternal(photoURI);
        setMarketingConsent(marketing);
        setThirdPartySharingConsent(thirdParty);
        setInterestList(interestList);
    }

    private void setName(String name) {
        this.name = new Name(name);
    }

    private void setPhoneNumber(PhoneNumber number) {
        if(number != null) {
            this.phoneNumber = number;
        }
    }

    private void setReaderNumber(ReaderNumber readerNumber) {
        if(readerNumber != null) {
            this.readerNumber = readerNumber;
        }
    }

    private void setBirthDate(BirthDate date) {
        if(date != null) {
            this.birthDate = date;
        }
    }

    public void applyPatch(final long currentVersion, final UpdateReaderRequest request, String photoURI, List<Genre> interestList,
                           String changedBy) {
        if(currentVersion != getVersion()) {
            throw new ConflictException("Provided version does not match latest version of this object");
        }

        String birthDate = request.getBirthDate();
        String phoneNumber = request.getPhoneNumber();
        boolean marketing = request.getMarketing();
        boolean thirdParty = request.getThirdParty();
        String fullName = request.getFullName();

        final boolean onlyPhoto = photoURI != null && fullName == null && birthDate == null && phoneNumber == null
                && interestList == null && marketing == this.marketingConsent
                && thirdParty == this.thirdPartySharingConsent;

        if(fullName != null) {
            setName(fullName);
        }

        if(birthDate != null) {
            setBirthDate(new BirthDate(birthDate));
        }

        if(phoneNumber != null) {
            setPhoneNumber(new PhoneNumber(phoneNumber));
        }

        if(marketing != this.marketingConsent) {
            setMarketingConsent(marketing);
        }

        if(thirdParty != this.thirdPartySharingConsent) {
            setThirdPartySharingConsent(thirdParty);
        }

        if(photoURI != null) {
            changePhoto(photoURI, changedBy);
        }

        if(interestList != null) {
            this.interestList = interestList;
        }

        if(!onlyPhoto) {
            this.contentStamp = contentStamp.changedBy(changedBy);
        }
    }

    public void replaceContent(String username, String name, String birthDate, String phoneNumber, boolean gdpr, boolean marketing, boolean thirdParty, List<Genre> interestList, ChangeStamp stamp) {
        this.username = username;
        setName(name);
        setBirthDate(new BirthDate(birthDate));
        setPhoneNumber(new PhoneNumber(phoneNumber));
        setGdprConsent(gdpr);
        setMarketingConsent(marketing);
        setThirdPartySharingConsent(thirdParty);
        setInterestList(interestList);
        this.contentStamp = stamp;
    }

    public void replaceInterest(Genre redundant, Genre replacement, String mergedBy) {
        final Set<Genre> interests = new LinkedHashSet<>();
        for (Genre interest : interestList)
            interests.add(interest == redundant ? replacement : interest);
        this.interestList = new ArrayList<>(interests);
        this.contentStamp = contentStamp.mergedBy(mergedBy);
    }

    public void awaitAccount(long accountId) {
        this.pendingAccountId = accountId;
    }

    public void confirmAccount() {
        this.pendingAccountId = null;
    }

    public void removePhoto(long desiredVersion, String changedBy) {
        if(desiredVersion != getVersion()) {
            throw new ConflictException("Provided version does not match latest version of this object");
        }

        changePhoto(null, changedBy);
    }

    public String getReaderNumber(){
        return this.readerNumber.toString();
    }

    public String getName() {
        return this.name.toString();
    }

    public String getPhoneNumber() { return this.phoneNumber.toString();}

    protected ReaderDetails() {
        // for ORM only
    }
}
