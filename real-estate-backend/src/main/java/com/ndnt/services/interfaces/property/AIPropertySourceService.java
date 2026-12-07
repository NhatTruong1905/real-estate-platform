package com.ndnt.services.interfaces.property;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AIPropertySourceService {
    Optional<Map<String, Object>> findById(Integer id);

    List<Map<String, Object>> page(Integer after, Integer limit);

    List<Map<String, Object>> resolve(List<Integer> ids);
}
