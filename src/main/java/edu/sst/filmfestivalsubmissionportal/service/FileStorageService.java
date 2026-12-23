package edu.sst.filmfestivalsubmissionportal.service;

import org.springframework.web.multipart.MultipartFile;

public interface FileStorageService {

    /**
     * Validates and persists a poster image for the given film entry.
     *
     * @param entryId film entry identifier
     * @param file    uploaded multipart image
     * @return stored poster URL or relative reference
     */
    String storePoster(Long entryId, MultipartFile file);
}
