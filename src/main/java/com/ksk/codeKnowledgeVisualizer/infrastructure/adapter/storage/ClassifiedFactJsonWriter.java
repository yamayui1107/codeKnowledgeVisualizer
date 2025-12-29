package com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ksk.codeKnowledgeVisualizer.domain.entity.ClassifiedFact;

import org.springframework.stereotype.Component;

/**
 * ClassifiedFact を JSON として出力する簡易なライター。
 *
 * Requirements 2.3: 分類結果のJSON出力機能 を満たす。
 */
@Component
public class ClassifiedFactJsonWriter {

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 分類結果をJSON文字列としてシリアライズする。
     */
    public String toJson(List<ClassifiedFact> facts) {
        try {
            return objectMapper.writeValueAsString(facts);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize ClassifiedFact list to JSON", e);
        }
    }

    /**
     * 分類結果を指定ファイルにJSONとして書き出す。
     */
    public void writeToFile(List<ClassifiedFact> facts, Path path) {
        String json = toJson(facts);
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, json);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to write ClassifiedFact JSON to file: " + path, e);
        }
    }
}





