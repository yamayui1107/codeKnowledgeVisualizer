package com.ksk.codeKnowledgeVisualizer.property;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.IR;
import com.ksk.codeKnowledgeVisualizer.domain.repository.FactRepository;
import com.ksk.codeKnowledgeVisualizer.domain.repository.IRRepository;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactMetadata;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.FactData;
import com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.storage.JsonFileFactRepository;
import com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.storage.JsonFileIRRepository;
import net.jqwik.api.Label;
import net.jqwik.api.Property;
import org.assertj.core.api.Assertions;

/**
 * ストレージ層の基本的な保存・読み込み動作を検証するテスト。
 */
class JsonFileRepositoryTest {

    @Property(tries = 3)
    @Label("FactRepositoryはFactの保存・読み込みができる")
    void factRepositoryCanSaveAndLoad() throws Exception {
        Path tempFile = Files.createTempFile("facts-", ".json");
        FactRepository repo = new JsonFileFactRepository(tempFile.toString());

        Fact fact = Fact.builder()
                .id("f1")
                .type(FactType.CLASS)
                .sourceLocation(SourceLocation.builder()
                        .filePath("Sample.java")
                        .startLine(1)
                        .endLine(1)
                        .className("Sample")
                        .methodName("m")
                        .build())
                .data(DummyFactData.INSTANCE)
                .metadata(FactMetadata.builder()
                        .extractedAt(LocalDateTime.of(2020, 1, 1, 0, 0))
                        .language("java")
                        .version("17")
                        .build())
                .build();

        repo.save(fact);

        Assertions.assertThat(repo.findById("f1"))
                .isPresent()
                .contains(fact);

        List<Fact> byPath = repo.findBySourcePath("Sample.java");
        Assertions.assertThat(byPath).contains(fact);
    }

    @Property(tries = 3)
    @Label("IRRepositoryはIRの保存・読み込みができる")
    void irRepositoryCanSaveAndLoad() throws Exception {
        Path tempFile = Files.createTempFile("irs-", ".json");
        IRRepository repo = new JsonFileIRRepository(tempFile.toString());

        IR ir = IR.builder()
                .id("ir1")
                .version("1.0")
                .createdAt(LocalDateTime.of(2020, 1, 1, 0, 0))
                .updatedAt(LocalDateTime.of(2020, 1, 1, 0, 0))
                .groupId("g1")
                .name("name")
                .responsibility("resp")
                .behavior("beh")
                .intent("intent")
                .risks(List.of("r1"))
                .components(List.of())
                .boundaries(List.of())
                .constraints(List.of())
                .dependencies(List.of())
                .factIds(List.of("f1"))
                .questions(List.of())
                .qaEntryIds(List.of())
                .embeddingText("emb")
                .build();

        repo.save(ir);

        Assertions.assertThat(repo.findById("ir1"))
                .isPresent()
                .contains(ir);

        Assertions.assertThat(repo.findAll())
                .contains(ir);
    }

    enum DummyFactData implements FactData {
        INSTANCE
    }
}


