package edu.sst.filmfestivalsubmissionportal.service;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class TagUtils {

    private TagUtils() {
    }

    static Set<String> sanitize(Set<String> rawTags) {
        if (rawTags == null || rawTags.isEmpty()) {
            return new LinkedHashSet<>();
        }
        Map<String, String> uniqueByLower = new LinkedHashMap<>();
        for (String raw : rawTags) {
            if (raw == null) {
                continue;
            }
            String trimmed = raw.trim();
            if (!trimmed.isEmpty()) {
                uniqueByLower.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
            }
        }
        return new LinkedHashSet<>(uniqueByLower.values());
    }
}
