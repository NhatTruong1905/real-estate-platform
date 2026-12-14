package com.ndnt.services.impl.storage;

import com.ndnt.controlleradvices.exceptions.StorageProblem;
import com.ndnt.services.interfaces.storage.ImageStorageService;
import com.ndnt.services.interfaces.storage.ObjectStorage;
import com.ndnt.model.entity.PropertyImageEntity;
import com.ndnt.repositories.PropertyImageRepository;
import com.ndnt.repositories.PropertyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.Collection;
import java.util.Map;
import java.util.LinkedHashMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class ImageStorageServiceImpl implements ImageStorageService {
    private final ImageProcessor processor;
    private final ObjectStorage storage;
    private final StorageCleanup cleanup;
    private final PropertyImageRepository propertyImages;
    private final PropertyRepository properties;

    @Override
    public String uploadAvatar(MultipartFile file) {
        return upload(processor.process(file, true), "avatar/" + UUID.randomUUID() + "/" + UUID.randomUUID());
    }

    @Override
    public List<String> uploadProperty(Integer propertyId, List<MultipartFile> files, int retainedCount) {
        if (propertyId == null || propertyId <= 0) throw new IllegalArgumentException("Invalid property ID");
        List<MultipartFile> selected = files == null ? List.of() : files.stream().filter(Objects::nonNull)
                .filter(file -> !file.isEmpty() || (file.getOriginalFilename() != null && !file.getOriginalFilename().isBlank())).toList();
        if (selected.size() + retainedCount > 10)
            throw new StorageProblem(400, "TOO_MANY_IMAGES", "Mỗi bài đăng tối đa 10 ảnh");
        List<ImageProcessor.Image> images = selected.stream().map(file -> processor.process(file, false)).toList();
        List<String> urls = new ArrayList<>();
        long batch = System.currentTimeMillis();
        for (int i = 0; i < images.size(); i++) {
            String key = "properties/" + propertyId + "/" + String.format(Locale.ROOT, "%013d-%02d-", batch, i) + UUID.randomUUID();
            urls.add(upload(images.get(i), key));
        }
        return urls;
    }

    private String upload(ImageProcessor.Image image, String objectName) {
        if (!TransactionSynchronizationManager.isActualTransactionActive() || !TransactionSynchronizationManager.isSynchronizationActive())
            throw new IllegalStateException("Image upload requires a database transaction");
        String key = objectName + "." + image.extension();
        String url = storage.publicUrl(key);
        if (url == null || !url.startsWith("https://") || url.length() > 255)
            throw new StorageProblem(500, "STORAGE_CONFIGURATION", "URL ảnh không hợp lệ hoặc dài quá 255 ký tự");
        Long intent = cleanup.planUpload(key, url);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                processAfterCommit(intent);
            }

            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    try {
                        cleanup.rollbackUpload(intent);
                    } catch (Exception ex) {
                        log.warn("Storage rollback cleanup deferred task={}", intent);
                    }
                }
            }
        });
        try {
            storage.put(key, image);
            cleanup.completeUpload(intent);
            return url;
        } catch (Exception ex) {
            throw StorageProblem.unavailable();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> propertyImages(Integer propertyId) {
        return propertyImages(List.of(propertyId)).getOrDefault(propertyId, List.of());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Integer, List<String>> propertyImages(Collection<Integer> propertyIds) {
        Map<Integer, List<String>> result = new LinkedHashMap<>();
        if (propertyIds.isEmpty()) return result;
        for (PropertyImageEntity image : propertyImages.findByProperty_IdInOrderByProperty_IdAscSortOrderAsc(propertyIds)) {
            result.computeIfAbsent(image.getProperty().getId(), id -> new ArrayList<>()).add(image.getUrl());
        }
        return result;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void replacePropertyImages(Integer propertyId, List<String> urls) {
        if (urls.size() > 10 || urls.stream().distinct().count() != urls.size())
            throw new StorageProblem(400, "INVALID_IMAGES", "Danh sách ảnh không hợp lệ hoặc vượt quá 10 ảnh");
        List<PropertyImageEntity> rows = new ArrayList<>();
        for (int order = 0; order < urls.size(); order++) {
            String url = urls.get(order);
            String key = storage.managedKey(url).filter(value -> value.startsWith("properties/" + propertyId + "/"))
                    .orElseThrow(() -> new StorageProblem(400, "INVALID_IMAGES", "Ảnh không thuộc bài đăng này"));
            PropertyImageEntity image = new PropertyImageEntity();
            image.setProperty(properties.getReferenceById(propertyId));
            image.setObjectKey(key);
            image.setUrl(url);
            image.setSortOrder(order);
            rows.add(image);
        }
        propertyImages.deleteForProperty(propertyId);
        propertyImages.saveAll(rows);
    }

    @Override
    public void retire(String trustedUrl) {
        Long intent = cleanup.retire(trustedUrl);
        if (intent != null) TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                processAfterCommit(intent);
            }
        });
    }

    private void processAfterCommit(Long intent) {
        try {
            cleanup.process(intent);
        } catch (Exception ex) {
            log.warn("Storage cleanup deferred task={}", intent);
        }
    }
}
