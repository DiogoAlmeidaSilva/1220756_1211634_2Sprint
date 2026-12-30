package pt.psoft.g1.psoftg1.authormanagement.model;

import jakarta.persistence.*;
import lombok.Getter;
import org.hibernate.StaleObjectStateException;
import org.springframework.data.domain.Persistable;
import pt.psoft.g1.psoftg1.authormanagement.services.UpdateAuthorRequest;
import pt.psoft.g1.psoftg1.exceptions.ConflictException;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.shared.model.EntityWithPhoto;
import pt.psoft.g1.psoftg1.shared.model.Name;

@Entity
public class Author extends EntityWithPhoto implements Persistable<Long> {
    @Id
    @Column(name = "AUTHOR_NUMBER")
    @Getter
    private long authorNumber;

    @Version
    @Column(name = "VERSION")
    private long lockVersion;

    @Embedded
    private Name name;

    @Embedded
    private Bio bio;

    @Transient
    private boolean isNew = true;

    public void setName(String name) {
        this.name = new Name(name);
    }

    public void setBio(String bio) {
        this.bio = new Bio(bio);
    }

    @Override
    public Long getId() {
        return authorNumber;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        isNew = false;
    }

    public Author(String name, String bio, String photoURI) {
        this(AuthorNumberGenerator.generate(), name, bio, photoURI);
    }

    private Author(long authorNumber, String name, String bio, String photoURI) {
        this.authorNumber = authorNumber;
        setName(name);
        setBio(bio);
        setPhotoInternal(photoURI);
    }

    public static Author withNumber(long authorNumber, String name, String bio, String photoURI) {
        return new Author(authorNumber, name, bio, photoURI);
    }

    protected Author() {
        // got ORM only
    }

    public void applyPatch(final long desiredVersion, final UpdateAuthorRequest request, final String changedBy) {
        if (getVersion() != desiredVersion)
            throw new StaleObjectStateException("Object was already modified by another user", this.authorNumber);
        if (request.getName() != null)
            setName(request.getName());
        if (request.getBio() != null)
            setBio(request.getBio());
        if (request.getPhotoURI() != null)
            changePhoto(request.getPhotoURI(), changedBy);

        final boolean onlyPhoto = request.getPhotoURI() != null && request.getName() == null
                && request.getBio() == null;
        if (!onlyPhoto)
            this.contentStamp = contentStamp.changedBy(changedBy);
    }

    public void replaceContent(String name, String bio, ChangeStamp stamp) {
        setName(name);
        setBio(bio);
        this.contentStamp = stamp;
    }

    public void removePhoto(long desiredVersion, String changedBy) {
        if (desiredVersion != getVersion()) {
            throw new ConflictException("Provided version does not match latest version of this object");
        }

        changePhoto(null, changedBy);
    }

    public String getName() {
        return this.name.toString();
    }

    public String getBio() {
        return this.bio.toString();
    }
}
