package pt.psoft.g1.psoftg1.replication;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pt.psoft.g1.psoftg1.shared.model.Photo;
import pt.psoft.g1.psoftg1.shared.services.FileStorageService;

@Component
@RequiredArgsConstructor
public class PhotoTransfer {
    private final FileStorageService fileStorageService;

    public PhotoAMQP toEvent(Photo photo) {
        if (photo == null)
            return null;
        return new PhotoAMQP(photo.getPhotoFile(), fileStorageService.getFile(photo.getPhotoFile()));
    }

    public void store(PhotoAMQP photo) {
        if (photo != null && photo.getContent() != null)
            fileStorageService.saveFile(photo.getFileName(), photo.getContent());
    }

    public void delete(String fileName) {
        fileStorageService.deleteFileIfExists(fileName);
    }
}
