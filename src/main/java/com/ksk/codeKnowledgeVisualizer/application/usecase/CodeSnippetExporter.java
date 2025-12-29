package com.ksk.codeKnowledgeVisualizer.application.usecase;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.IR;
import com.ksk.codeKnowledgeVisualizer.domain.repository.FactRepository;
import com.ksk.codeKnowledgeVisualizer.domain.repository.IRRepository;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.StructureFactData;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * SourceLocation を元にソースコードをチャンク化し、クラス／メソッド単位のスニペット Markdown を出力するユースケース。
 *
 * ここではクラス単位のスニペット（Structure Fact ベース）に絞った簡易実装とする。
 */
@Component
public class CodeSnippetExporter {

    private static final Logger log = LoggerFactory.getLogger(CodeSnippetExporter.class);

    private final FactRepository factRepository;
    private final IRRepository irRepository;
    private final CodeSnippetLLMService codeSnippetLLMService;

    public CodeSnippetExporter(
            FactRepository factRepository,
            IRRepository irRepository,
            Optional<CodeSnippetLLMService> codeSnippetLLMService) {
        this.factRepository = factRepository;
        this.irRepository = irRepository;
        this.codeSnippetLLMService = codeSnippetLLMService.orElse(null);
    }

    /**
     * クラス単位のコードスニペット Markdown を docs/snippets 配下に出力する。
     *
     * @param docsDir ドキュメント出力ディレクトリ（例: docs）
     *
     * <p>
     * ソースコードのパスは {@link SourceLocation#getFilePath()} に保存されている値をそのまま利用する。<br>
     * つまり、最初の解析時に保存したパス（相対／絶対）だけを前提とし、
     * 追加で <code>sourceRoot</code> を指定する必要がないようにしている。
     * </p>
     */
    public void exportSnippets(Path docsDir) throws IOException {
        List<Fact> facts = factRepository.findAll();
        if (facts.isEmpty()) {
            log.info("No facts found. Skipping snippet export.");
            return;
        }

        List<IR> irs = irRepository.findAll();

        Path snippetsDir = docsDir.resolve("snippets");
        Files.createDirectories(snippetsDir);

        // Structure Fact（クラス）だけ対象とする
        List<Fact> structureFacts = facts.stream()
                .filter(f -> f.getData() instanceof StructureFactData)
                .filter(f -> f.getSourceLocation() != null)
                .sorted(Comparator.comparing(f -> {
                    StructureFactData d = (StructureFactData) f.getData();
                    return Optional.ofNullable(d.getPackageName()).orElse("") + "." + Optional.ofNullable(d.getName()).orElse("");
                }))
                .toList();

        for (Fact fact : structureFacts) {
            SourceLocation loc = fact.getSourceLocation();
            String filePath = loc.getFilePath();
            if (filePath == null || filePath.isBlank()) {
                continue;
            }

            // SourceLocation に保存されたパスをそのまま利用する
            Path sourceFile = Path.of(filePath).normalize();
            if (!Files.exists(sourceFile)) {
                log.warn("Source file not found for snippet export: {}", sourceFile.toAbsolutePath());
                continue;
            }

            String code = extractCodeSnippet(sourceFile, loc.getStartLine(), loc.getEndLine());
            StructureFactData data = (StructureFactData) fact.getData();

            String fqcn = (data.getPackageName() != null && !data.getPackageName().isBlank())
                    ? data.getPackageName() + "." + data.getName()
                    : data.getName();

            String filenameSafeFqcn = fqcn.replace('.', '_');
            Path target = snippetsDir.resolve("Class-" + filenameSafeFqcn + ".md");

            String markdown = renderSnippetMarkdown(fact, irs, code, fqcn);
            Files.writeString(target, markdown, StandardCharsets.UTF_8);

            log.info("Exported code snippet: {}", target.toAbsolutePath());
        }
    }

    private String extractCodeSnippet(Path sourceFile, int startLine, int endLine) throws IOException {
        List<String> lines = Files.readAllLines(sourceFile, StandardCharsets.UTF_8);
        int from = Math.max(1, startLine);
        int to = (endLine > 0 && endLine <= lines.size()) ? endLine : lines.size();

        return lines.subList(from - 1, to).stream().collect(Collectors.joining("\n"));
    }

    private String renderSnippetMarkdown(Fact fact, List<IR> irs, String code, String fqcn) {
        SourceLocation loc = fact.getSourceLocation();
        StructureFactData data = (StructureFactData) fact.getData();

        String filePath = Optional.ofNullable(loc.getFilePath()).orElse("");
        String className = Optional.ofNullable(data.getName()).orElse("");

        // IR / ComponentType / groupId などをメタデータとして付与
        Optional<IR> relatedIr = irs.stream()
                .filter(ir -> ir.getFactIds() != null && ir.getFactIds().contains(fact.getId()))
                .findFirst();

        String groupId = relatedIr.map(IR::getGroupId).orElse("");
        String irName = relatedIr.map(IR::getName).orElse("");

        String componentType = relatedIr
                .map(IR::getComponents)
                .orElse(List.of())
                .stream()
                .filter(c -> className.equals(c.getName()))
                .map(c -> c.getType() != null ? c.getType().name() : "")
                .findFirst()
                .orElse("");

        String boundaryTypes = relatedIr
                .map(IR::getBoundaries)
                .orElse(List.of())
                .stream()
                .filter(b -> b.getType() != null)
                .map(b -> b.getType().name())
                .distinct()
                .collect(Collectors.joining(","));

        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(className).append("\n\n");

        sb.append("## メタデータ\n\n");
        sb.append("- filePath: `").append(filePath).append("`\n");
        sb.append("- className: `").append(className).append("`\n");
        sb.append("- fqcn: `").append(fqcn).append("`\n");
        sb.append("- lines: ").append(loc.getStartLine());
        if (loc.getEndLine() > 0 && loc.getEndLine() != loc.getStartLine()) {
            sb.append("-").append(loc.getEndLine());
        }
        sb.append("\n");
        if (!groupId.isBlank()) {
            sb.append("- groupId: `").append(groupId).append("`\n");
        }
        if (!irName.isBlank()) {
            sb.append("- groupName: `").append(irName).append("`\n");
        }
        if (!componentType.isBlank()) {
            sb.append("- componentType: `").append(componentType).append("`\n");
        }
        if (!boundaryTypes.isBlank()) {
            sb.append("- boundaryTypes: `").append(boundaryTypes).append("`\n");
        }
        sb.append("\n");

        // オプションの LLM 要約
        if (codeSnippetLLMService != null) {
            String groupName = !irName.isBlank() ? irName : groupId;
            String summary = codeSnippetLLMService.summarizeSnippet(fqcn, code, groupName, componentType, boundaryTypes);
            if (summary != null && !summary.isBlank()) {
                sb.append("## サマリ\n\n");
                sb.append(summary).append("\n\n");
            }
        }

        sb.append("## コード\n\n");
        sb.append("```java\n");
        sb.append(code).append("\n");
        sb.append("```\n");

        return sb.toString();
    }
}


