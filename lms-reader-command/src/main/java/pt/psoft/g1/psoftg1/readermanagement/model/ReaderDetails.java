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

    /**
     * Id of the login account in lms-authN+users-command, where the username can be changed. It is null in the readers
     * whose account was not created with them.
     */
    @Getter
    private Long accountId;

    /** Null in the readers stored before it existed, which are active. */
    @Embedded
    private Membership membership = Membership.initial();

    /**
     * Identifies the last request to close the membership, or null once it is answered. Only the replica that received
     * the request has it, so only that one handles the answers.
     */
    @Getter
    private String pendingClosureId;

    /** When the request that waits for an answer was last sent, in milliseconds. */
    private Long closureSentAt;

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
        this.accountId = pendingAccountId;
        this.pendingAccountId = null;
    }

    public Membership getMembership() {
        return membership == null ? Membership.initial() : membership;
    }

    public void learnAccountId(Long id) {
        if (accountId == null)
            this.accountId = id;
    }

    /**
     * It can be called again if the closure was interrupted. The answers to the previous request are then ignored, but the
     * lendings are not verified again if they already were, because the account may be disabled.
     */
    public void startClosure(String closureId, String changedBy) {
        if (pendingAccountId != null)
            throw new ConflictException("The account of this reader is still being created");
        if (getMembership().getStatus() == MembershipStatus.CLOSED)
            throw new ConflictException("The membership of this reader is already closed");
        if (getMembership().getStatus() != MembershipStatus.DISABLING_ACCOUNT)
            this.membership = getMembership().changedTo(MembershipStatus.CLOSING, null, changedBy);
        this.pendingClosureId = closureId;
    }

    public void approveClosure(String changedBy) {
        this.membership = getMembership().changedTo(MembershipStatus.DISABLING_ACCOUNT, null, changedBy);
    }

    public void closureSent() {
        this.closureSentAt = System.currentTimeMillis();
    }

    public void refuseClosure(String reason, String changedBy) {
        this.membership = getMembership().changedTo(MembershipStatus.ACTIVE, reason, changedBy);
        forgetClosure();
    }

    public void completeClosure(String changedBy) {
        this.membership = getMembership().changedTo(MembershipStatus.CLOSED, null, changedBy);
        forgetClosure();
    }

    public void forgetClosure() {
        this.pendingClosureId = null;
        this.closureSentAt = null;
    }

    public boolean replaceMembership(Membership newMembership) {
        if (!newMembership.getStamp().isNewerThan(getMembership().getStamp()))
            return false;
        this.membership = newMembership;
        return true;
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
