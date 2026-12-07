package com.ndnt.services.interfaces.storage;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ImageStorageService {
    String uploadAvatar(MultipartFile file);

    List<String> uploadProperty(Integer propertyId, List<MultipartFile> files, int retainedCount);

    List<String> propertyImages(Integer propertyId);

    void retire(String trustedUrl);
}
