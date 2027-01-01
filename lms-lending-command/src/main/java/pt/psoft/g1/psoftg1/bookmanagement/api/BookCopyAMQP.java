package pt.psoft.g1.psoftg1.bookmanagement.api;

import java.util.UUID;

public record BookCopyAMQP(UUID bookCopyId, String status) {
    public boolean isLost() {
        return "LOST".equals(status);
    }
}
