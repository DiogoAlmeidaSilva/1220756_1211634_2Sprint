package pt.psoft.g1.psoftg1.shared.model;

import jakarta.annotation.Nullable;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.OneToOne;
import lombok.Getter;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Objects;

@Getter
@MappedSuperclass
public abstract class EntityWithPhoto {
    @Nullable
    @OneToOne(cascade = CascadeType.ALL)
    @JoinColumn(name = "photo_id")
    protected Photo photo;

    @Embedded
    @AttributeOverride(name = "version", column = @Column(name = "CONTENT_VERSION"))
    @AttributeOverride(name = "modifiedAt", column = @Column(name = "MODIFIED_AT"))
    @AttributeOverride(name = "modifiedBy", column = @Column(name = "MODIFIED_BY"))
    protected ChangeStamp contentStamp = ChangeStamp.initial();

    @Embedded
    @AttributeOverride(name = "version", column = @Column(name = "PHOTO_VERSION"))
    @AttributeOverride(name = "modifiedAt", column = @Column(name = "PHOTO_MODIFIED_AT"))
    @AttributeOverride(name = "modifiedBy", column = @Column(name = "PHOTO_MODIFIED_BY"))
    protected ChangeStamp photoStamp = ChangeStamp.initial();

    public Long getVersion() {
        return contentStamp.getVersion() + photoStamp.getVersion();
    }

    public void markCreated(ChangeStamp contentStamp, ChangeStamp photoStamp) {
        this.contentStamp = contentStamp;
        this.photoStamp = photoStamp;
    }

    public void replacePhoto(String photoURI, ChangeStamp stamp) {
        final String current = photo == null ? null : photo.getPhotoFile();
        if (!Objects.equals(current, photoURI))
            setPhotoInternal(photoURI);
        this.photoStamp = stamp;
    }

    protected void changePhoto(String photoURI, String changedBy) {
        setPhotoInternal(photoURI);
        this.photoStamp = photoStamp.changedBy(changedBy);
    }

    // This method is used by the mapper in order to set the photo. This will call the setPhotoInternal method that
    // will contain all the logic to set the photo
    public void setPhoto(String photoUri) {
        this.setPhotoInternal(photoUri);
    }

    protected void setPhotoInternal(String photoURI) {
        if (photoURI == null) {
            this.photo = null;
        } else {
            try {
                // If the Path object instantiation succeeds, it means that we have a valid Path
                this.photo = new Photo(Path.of(photoURI));
            } catch (InvalidPathException e) {
                // For some reason it failed, let's set to null to avoid invalid references to photos
                this.photo = null;
            }
        }
    }
}
