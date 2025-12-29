package com.ksk.codeKnowledgeVisualizer.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.IR;
import com.ksk.codeKnowledgeVisualizer.domain.repository.FactRepository;
import com.ksk.codeKnowledgeVisualizer.domain.repository.IRRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IRDocumentExporterTest {

    @TempDir
    Path tempDir;

    @Test
    void usesIrDocumentationLLMServiceWhenPresent() throws IOException {
        // given
        String groupId = "group-1";
        IR ir = IR.builder()
                .id("ir-1")
                .groupId(groupId)
                .version("1.0")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        InMemoryIRRepository irRepository = new InMemoryIRRepository(List.of(ir));
        FactRepository factRepository = new NoopFactRepository();

        IRDocumentationLLMService llmService =
                (targetIr, baseMarkdown) -> "# formatted-" + targetIr.getId() + "\n";

        IRDocumentExporter exporter =
                new IRDocumentExporter(irRepository, factRepository, Optional.of(llmService));

        // when
        exporter.exportAll(tempDir);

        // then: docsRootDir/groups/group-<groupId>.md に出力される想定
        Path output = tempDir.resolve("groups").resolve("group-" + groupId + ".md");
        assertThat(Files.exists(output)).isTrue();
        String content = Files.readString(output);
        assertThat(content).startsWith("# formatted-ir-1");
    }

    private static class InMemoryIRRepository implements IRRepository {

        private final List<IR> store;

        private InMemoryIRRepository(List<IR> store) {
            this.store = store;
        }

        @Override
        public void save(IR ir) {
            throw new UnsupportedOperationException("save is not used in this test");
        }

        @Override
        public Optional<IR> findById(String id) {
            return store.stream().filter(it -> it.getId().equals(id)).findFirst();
        }

        @Override
        public List<IR> findAll() {
            return store;
        }
    }

    private static class NoopFactRepository implements FactRepository {

        @Override
        public void save(Fact fact) {
            // no-op
        }

        @Override
        public void saveAll(List<Fact> facts) {
            // no-op
        }

        @Override
        public Optional<Fact> findById(String id) {
            return Optional.empty();
        }

        @Override
        public List<Fact> findBySourcePath(String sourcePath) {
            return List.of();
        }

        @Override
        public List<Fact> findAll() {
            return List.of();
        }
    }
}


