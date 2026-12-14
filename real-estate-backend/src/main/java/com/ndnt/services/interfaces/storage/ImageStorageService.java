package com.ndnt.services.interfaces.storage;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Collection;
import java.util.Map;

public interface ImageStorageService {
    String uploadAvatar(MultipartFile file);

    List<String> uploadProperty(Integer propertyId, List<MultipartFile> files, int retainedCount);

    List<String> propertyImages(Integer propertyId);

    Map<Integer, List<String>> propertyImages(Collection<Integer> propertyIds);

    void replacePropertyImages(Integer propertyId, List<String> urls);

    void retire(String trustedUrl);
}
