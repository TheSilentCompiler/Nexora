package com.nexora.service;

import java.util.List;
import java.util.Map;

public interface CourseLookup {
    Map<String, Object> findByCode(String code);
    List<Map<String, Object>> search(String query);
}
