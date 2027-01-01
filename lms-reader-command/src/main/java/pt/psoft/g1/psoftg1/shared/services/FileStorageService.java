/*
 * Copyright (c) 2022-2024 the original author or authors.
 *
 * MIT License
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
 * associated documentation files (the "Software"), to deal in the Software without restriction,
 * including without limitation the rights to use, copy, modify, merge, publish, distribute,
 * sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or
 * substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT
 * NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM,
 * DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package pt.psoft.g1.psoftg1.shared.services;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

import jakarta.validation.ValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.exceptions.FileStorageException;

/**
 * <p>
 * code based on https://github.com/callicoder/spring-boot-file-upload-download-rest-api-example
 *
 *
 */
//@RequiredArgsConstructor
@Service
public class FileStorageService {

    private final Path fileStorageLocation;
    private long photoMaxSize;
    private final String[] validImageFormats = { "image/png", "image/jpeg" };

    @Autowired
    public FileStorageService(final FileStorageProperties fileStorageProperties) {
        this.fileStorageLocation = Paths.get(fileStorageProperties.getUploadDir()).toAbsolutePath().normalize();
        this.photoMaxSize = fileStorageProperties.getPhotoMaxSize();

        try {
            Files.createDirectories(fileStorageLocation);
        } catch (final Exception ex) {
            throw new FileStorageException("Could not create the directory where the uploaded files will be stored.",
                    ex);
        }
    }

    public void deleteFileIfExists(final String fileName) {
        try {
            Files.deleteIfExists(resolveInsideStorage(fileName));
        } catch (final IOException ex) {
            throw new FileStorageException("Could not delete file " + fileName, ex);
        }
    }

    public void saveFile(final String fileName, final byte[] content) {
        try {
            Files.write(resolveInsideStorage(fileName), content);
        } catch (final IOException ex) {
            throw new FileStorageException("Could not store file " + fileName, ex);
        }
    }

    private Path resolveInsideStorage(final String fileName) {
        final Path path = fileStorageLocation.resolve(fileName).normalize();
        if (!fileStorageLocation.equals(path.getParent()))
            throw new IllegalArgumentException("Invalid file name " + fileName);
        return path;
    }

    public byte[] getFile(final String fileName) {
        String photoPathString = this.fileStorageLocation + "/" + fileName;
        Path photoPath = Paths.get(photoPathString);
        byte[] image = null;
        try {
            image = Files.readAllBytes(photoPath);
        } catch (IOException e) {
            return null;
        }

        return image;
    }

    // Returns the string of the fileName of the file (UUID.FILE_FORMAT) stored in the uploads folder | null for error
    // or no photo
    public String getRequestPhoto(MultipartFile file) {
        if (file != null) {
            if (file.getSize() > photoMaxSize) {
                throw new ValidationException("Attached photo can't be bigger than " + photoMaxSize + " bytes");
            }

            int formatIndex = -1;
            String fileContentHeader = file.getContentType();

            if (fileContentHeader == null) {
                throw new ValidationException("Unknown file content header");
            }

            for (int i = 0; i < validImageFormats.length; i++) {
                if (!fileContentHeader.equals(validImageFormats[i])) {
                    continue;
                }

                formatIndex = i;
                break;
            }

            if (formatIndex == -1) {
                throw new ValidationException("Images can only be png or jpeg");
            }

            final String fileName = UUID.randomUUID() + (formatIndex == 0 ? ".png" : ".jpg");
            try {
                saveFile(fileName, file.getBytes());
            } catch (Exception e) {
                return null;
            }
            return fileName;
        }

        return null;
    }

    public Resource loadFileAsResource(final String fileName) {
        try {
            final Path filePath = fileStorageLocation.resolve(fileName).normalize();
            final Resource resource = new UrlResource(filePath.toUri());
            if (resource.exists()) {
                return resource;
            }
            throw new NotFoundException("File not found " + fileName);
        } catch (final MalformedURLException ex) {
            throw new NotFoundException("File not found " + fileName, ex);
        }
    }
}
