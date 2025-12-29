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

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.ksk.codeKnowledgeVisualizer.domain.entity.IR;
import com.ksk.codeKnowledgeVisualizer.domain.repository.IRRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * IR を JSON ファイルとして保存・読み込みするリポジトリ実装。
 */
@Component
public class JsonFileIRRepository implements IRRepository {

    private final Path storagePath;
    private final ObjectMapper objectMapper;

    private final Map<String, IR> cache = new ConcurrentHashMap<>();

    /**
     * docs.root-dir プロパティ（デフォルト: "docs"）を基準に
     * 解析結果 JSON を docs.root-dir/data/irs.json に保存する。
     * <p>
     * Spring から利用されるコンストラクタ。
     * </p>
     */
    @Autowired
    public JsonFileIRRepository(@Value("${docs.root-dir:docs}") String docsRootDir) {
        this(Path.of(docsRootDir, "data", "irs.json"));
    }

    /**
     * テストなどで任意のパスに保存したい場合に利用するコンストラクタ。
     */
    public JsonFileIRRepository(Path storagePath) {
        this.storagePath = storagePath;
        this.objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        loadAll();
    }

    @Override
    public synchronized void save(IR ir) {
        cache.put(ir.getId(), ir);
        persist();
    }

    @Override
    public Optional<IR> findById(String id) {
        return Optional.ofNullable(cache.get(id));
    }

    @Override
    public List<IR> findAll() {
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
            List<IR> irs = objectMapper.readValue(json, new TypeReference<List<IR>>() {});
            for (IR ir : irs) {
                cache.put(ir.getId(), ir);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load IRs from " + storagePath, e);
        }
    }

    private void persist() {
        try {
            Files.createDirectories(storagePath.getParent() != null ? storagePath.getParent() : Path.of("."));
            List<IR> irs = new ArrayList<>(cache.values());
            String json = objectMapper.writeValueAsString(irs);
            Files.writeString(storagePath, json);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to persist IRs to " + storagePath, e);
        }
    }
}


