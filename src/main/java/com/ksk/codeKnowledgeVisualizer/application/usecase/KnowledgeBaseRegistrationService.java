package com.ksk.codeKnowledgeVisualizer.application.usecase;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.ksk.codeKnowledgeVisualizer.application.port.output.KnowledgeBasePort;
import com.ksk.codeKnowledgeVisualizer.domain.entity.IR;
import com.ksk.codeKnowledgeVisualizer.domain.repository.IRRepository;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.BoundaryInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ComponentInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ConstraintInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ConstraintType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.KnowledgeDocument;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 既存の IR / IR ドキュメントを Dify などのナレッジベースに登録するユースケース。
 *
 * 現段階では、docs ディレクトリに出力済みの group-*.md を読み取り、
 * ファイル名から groupId を復元して IR を検索し、メタデータを付与した上で登録する。
 */
@Component
public class KnowledgeBaseRegistrationService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeBaseRegistrationService.class);

    private final IRRepository irRepository;
    private final KnowledgeBasePort knowledgeBasePort;

    public KnowledgeBaseRegistrationService(IRRepository irRepository, KnowledgeBasePort knowledgeBasePort) {
        this.irRepository = irRepository;
        this.knowledgeBasePort = knowledgeBasePort;
    }

    /**
     * docs ディレクトリ配下のドキュメント（レイヤーA/B/C）を Dify 等のナレッジベースへ登録する。
     *
     * - レイヤーA: <docs>/groups/group-*.md
     * - レイヤーB: <docs>/index/classes.md, <docs>/index/flows.md
     * - レイヤーC: <docs>/snippets/Class-*.md
     */
    public void pushIrDocsToKnowledgeBase(Path docsDir) throws IOException {
        pushLayerA(docsDir);
        pushLayerB(docsDir);
        pushLayerC(docsDir);
    }

    private void pushLayerA(Path docsDir) throws IOException {
        Path groupsDir = docsDir.resolve("groups");
        if (!Files.exists(groupsDir)) {
            log.warn("Groups directory does not exist: {}", groupsDir.toAbsolutePath());
            return;
        }

        try (Stream<Path> stream = Files.list(groupsDir)) {
            List<Path> groupDocs = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> {
                        String name = p.getFileName().toString();
                        return name.startsWith("group-") && name.endsWith(".md");
                    })
                    .toList();

            if (groupDocs.isEmpty()) {
                log.info("No group-*.md files found in groups directory: {}", groupsDir.toAbsolutePath());
                return;
            }

            for (Path docPath : groupDocs) {
                String fileName = docPath.getFileName().toString();
                String groupId = extractGroupId(fileName);
                if (groupId == null || groupId.isBlank()) {
                    log.warn("Failed to extract groupId from file name: {}", fileName);
                    continue;
                }

                String content = Files.readString(docPath, StandardCharsets.UTF_8);
                IR ir = irRepository.findById(groupId).orElse(null);

                String title = ir != null && ir.getName() != null && !ir.getName().isBlank()
                        ? ir.getName()
                        : groupId;

                Map<String, String> metadata = buildMetadata(groupId, ir);
                metadata.put("layer", "A");

                KnowledgeDocument document = KnowledgeDocument.builder()
                        .title(title)
                        .content(content)
                        .metadata(metadata)
                        .build();

                log.info("Registering IR document to knowledge base. groupId={}, file={}", groupId, docPath);
                knowledgeBasePort.registerDocument(document);
            }
        }
    }

    private void pushLayerB(Path docsDir) throws IOException {
        Path indexDir = docsDir.resolve("index");
        if (!Files.exists(indexDir)) {
            log.info("Index directory does not exist, skipping layer B push: {}", indexDir.toAbsolutePath());
            return;
        }

        // classes.md
        Path classes = indexDir.resolve("classes.md");
        if (Files.exists(classes)) {
            String content = Files.readString(classes, StandardCharsets.UTF_8);
            Map<String, String> metadata = new HashMap<>();
            metadata.put("layer", "B");
            metadata.put("kind", "classes");

            KnowledgeDocument document = KnowledgeDocument.builder()
                    .title("Class Index")
                    .content(content)
                    .metadata(metadata)
                    .build();

            log.info("Registering class index document to knowledge base. file={}", classes);
            knowledgeBasePort.registerDocument(document);
        }

        // flows.md
        Path flows = indexDir.resolve("flows.md");
        if (Files.exists(flows)) {
            String content = Files.readString(flows, StandardCharsets.UTF_8);
            Map<String, String> metadata = new HashMap<>();
            metadata.put("layer", "B");
            metadata.put("kind", "flows");

            KnowledgeDocument document = KnowledgeDocument.builder()
                    .title("Flow Index")
                    .content(content)
                    .metadata(metadata)
                    .build();

            log.info("Registering flow index document to knowledge base. file={}", flows);
            knowledgeBasePort.registerDocument(document);
        }
    }

    private void pushLayerC(Path docsDir) throws IOException {
        Path snippetsDir = docsDir.resolve("snippets");
        if (!Files.exists(snippetsDir)) {
            log.info("Snippets directory does not exist, skipping layer C push: {}", snippetsDir.toAbsolutePath());
            return;
        }

        try (Stream<Path> stream = Files.list(snippetsDir)) {
            List<Path> snippetDocs = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> {
                        String name = p.getFileName().toString();
                        return name.startsWith("Class-") && name.endsWith(".md");
                    })
                    .toList();

            if (snippetDocs.isEmpty()) {
                log.info("No Class-*.md files found in snippets directory: {}", snippetsDir.toAbsolutePath());
                return;
            }

            for (Path docPath : snippetDocs) {
                String fileName = docPath.getFileName().toString();
                String base = fileName.substring("Class-".length(), fileName.length() - ".md".length());
                String fqcn = base.replace('_', '.');

                String content = Files.readString(docPath, StandardCharsets.UTF_8);

                Map<String, String> metadata = new HashMap<>();
                metadata.put("layer", "C");
                metadata.put("fqcn", fqcn);
                metadata.put("fileName", fileName);

                KnowledgeDocument document = KnowledgeDocument.builder()
                        .title(fqcn)
                        .content(content)
                        .metadata(metadata)
                        .build();

                log.info("Registering snippet document to knowledge base. fqcn={}, file={}", fqcn, docPath);
                knowledgeBasePort.registerDocument(document);
            }
        }
    }

    private String extractGroupId(String fileName) {
        if (!fileName.startsWith("group-") || !fileName.endsWith(".md")) {
            return null;
        }
        return fileName.substring("group-".length(), fileName.length() - ".md".length());
    }

    private Map<String, String> buildMetadata(String groupId, IR ir) {
        Map<String, String> metadata = new HashMap<>();
        metadata.put("groupId", groupId);

        if (ir == null) {
            return metadata;
        }

        // boundaryTypes
        List<BoundaryInfo> boundaries = ir.getBoundaries();
        if (boundaries != null && !boundaries.isEmpty()) {
            Set<String> types = boundaries.stream()
                    .filter(b -> b.getType() != null)
                    .map(b -> b.getType().name())
                    .collect(Collectors.toSet());
            metadata.put("boundaryTypes", String.join(",", types));
        }

        // componentTypes
        List<ComponentInfo> components = ir.getComponents();
        if (components != null && !components.isEmpty()) {
            Set<String> componentTypes = components.stream()
                    .filter(c -> c.getType() != null)
                    .map(c -> c.getType().name())
                    .collect(Collectors.toSet());
            metadata.put("componentTypes", String.join(",", componentTypes));
        }

        // hasTransaction
        List<ConstraintInfo> constraints = ir.getConstraints();
        if (constraints != null && !constraints.isEmpty()) {
            boolean hasTransaction = constraints.stream()
                    .anyMatch(c -> c.getType() == ConstraintType.TRANSACTION);
            metadata.put("hasTransaction", Boolean.toString(hasTransaction));
        }

        // hasExternalApi (REST_CLIENT/JDBC/JPA/MQ を含むかどうか)
        if (boundaries != null && !boundaries.isEmpty()) {
            boolean hasExternalApi = boundaries.stream()
                    .anyMatch(b -> b.getType() != null);
            metadata.put("hasExternalApi", Boolean.toString(hasExternalApi));
        }

        return metadata;
    }
}


