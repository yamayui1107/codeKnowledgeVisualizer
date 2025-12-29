package com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fasterxml.jackson.databind.exc.InvalidDefinitionException;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.repository.FactRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Fact を JSON ファイルとして保存・読み込みするリポジトリ実装。
 *
 * 単純化のため、1つのJSONファイルに全Factを配列として保存する。
 */
@Component
public class JsonFileFactRepository implements FactRepository {

    private static final Logger log = LoggerFactory.getLogger(JsonFileFactRepository.class);

    private final Path storagePath;
    private final ObjectMapper objectMapper;

    // メモリキャッシュ（簡易実装）
    private final Map<String, Fact> cache = new ConcurrentHashMap<>();

    /**
     * docs.root-dir プロパティ（デフォルト: "docs"）を基準に
     * 解析結果 JSON を docs.root-dir/data/facts.json に保存する。
     * <p>
     * Spring から利用されるコンストラクタ。
     * </p>
     */
    @Autowired
    public JsonFileFactRepository(@Value("${docs.root-dir:docs}") String docsRootDir) {
        this(Path.of(docsRootDir, "data", "facts.json"));
    }

    /**
     * テストなどで任意のパスに保存したい場合に利用するコンストラクタ。
     */
    public JsonFileFactRepository(Path storagePath) {
        this.storagePath = storagePath;
        this.objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        loadAll();
    }

    @Override
    public synchronized void save(Fact fact) {
        cache.put(fact.getId(), fact);
        persist();
    }

    @Override
    public synchronized void saveAll(List<Fact> facts) {
        for (Fact f : facts) {
            cache.put(f.getId(), f);
        }
        persist();
    }

    @Override
    public Optional<Fact> findById(String id) {
        return Optional.ofNullable(cache.get(id));
    }

    @Override
    public List<Fact> findBySourcePath(String sourcePath) {
        return cache.values().stream()
                .filter(f -> f.getSourceLocation() != null
                        && sourcePath.equals(f.getSourceLocation().getFilePath()))
                .collect(Collectors.toList());
    }

    @Override
    public List<Fact> findAll() {
        return new ArrayList<>(cache.values());
    }

    private void loadAll() {
        if (!Files.exists(storagePath)) {
            return;
        }
        try {
            String json = Files.readString(storagePath);
            if (json.isBlank()) {
                return;
            }
            List<Fact> facts = objectMapper.readValue(json, new TypeReference<List<Fact>>() {});
            for (Fact f : facts) {
                cache.put(f.getId(), f);
            }
        } catch (InvalidDefinitionException e) {
            // 旧形式の facts.json など、現在のFactスキーマと非互換な場合は無視して起動を継続する
            log.warn("Failed to deserialize facts from {}. Existing file will be ignored.", storagePath, e);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load facts from " + storagePath, e);
        }
    }

    private void persist() {
        try {
            Files.createDirectories(storagePath.getParent() != null ? storagePath.getParent() : Path.of("."));
            List<Fact> facts = new ArrayList<>(cache.values());
            String json = objectMapper.writeValueAsString(facts);
            Files.writeString(storagePath, json);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to persist facts to " + storagePath, e);
        }
    }
}


