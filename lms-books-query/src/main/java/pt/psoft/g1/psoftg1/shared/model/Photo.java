package pt.psoft.g1.psoftg1.shared.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import pt.psoft.g1.psoftg1.replication.PhotoAMQP;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class Photo {
    private String fileName;
    private byte[] content;

    public static Photo from(PhotoAMQP photo) {
        return photo == null ? null : new Photo(photo.getFileName(), photo.getContent());
    }
}
