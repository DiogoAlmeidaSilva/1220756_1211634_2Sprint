package pt.psoft.g1.psoftg1.shared.api;

import jakarta.validation.ValidationException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import pt.psoft.g1.psoftg1.shared.model.Photo;

public final class PhotoResponse {

    private PhotoResponse() {
    }

    public static ResponseEntity<byte[]> of(Photo photo) {
        if (photo == null)
            return ResponseEntity.ok().build();

        final int dot = photo.getFileName().lastIndexOf('.');
        if (dot < 0)
            throw new ValidationException("Unable to get file extension");
        if (photo.getContent() == null)
            return ResponseEntity.ok().build();

        final boolean png = photo.getFileName().substring(dot + 1).equals("png");
        return ResponseEntity.ok().contentType(png ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG)
                .body(photo.getContent());
    }
}
