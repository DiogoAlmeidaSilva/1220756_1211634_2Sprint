package pt.psoft.g1.psoftg1.bookmanagement.api;

import pt.psoft.g1.psoftg1.bookmanagement.model.BookCopyStatus;

import java.util.UUID;

public record BookCopyAMQP(UUID bookCopyId, BookCopyStatus status) {
}
