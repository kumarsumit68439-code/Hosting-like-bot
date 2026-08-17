package com.example.appbuilder.compiler;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class GeneratedProject {
    private final Map<String, String> files = new LinkedHashMap<>();

    public void put(String relativePath, String content) {
        files.put(relativePath, content);
    }

    public Map<String, String> files() {
        return Collections.unmodifiableMap(files);
    }
}
