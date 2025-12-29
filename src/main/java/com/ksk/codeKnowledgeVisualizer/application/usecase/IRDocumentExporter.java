package com.ksk.codeKnowledgeVisualizer.application.usecase;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.IR;
import com.ksk.codeKnowledgeVisualizer.domain.repository.FactRepository;
import com.ksk.codeKnowledgeVisualizer.domain.repository.IRRepository;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.BoundaryInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ComponentInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ConstraintInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.DependencyInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Question;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * IR と Fact を元に、人間が読みやすい Markdown ドキュメントを生成するユースケース。
 *
 * 1 IR = 1 ドキュメント (group-<groupId>.md) を出力する。
 */
@Component
public class IRDocumentExporter {

    private static final Logger log = LoggerFactory.getLogger(IRDocumentExporter.class);

    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.JAPAN);

    private final IRRepository irRepository;
    private final FactRepository factRepository;
    private final IRDocumentationLLMService irDocumentationLLMService;

    public IRDocumentExporter(
            IRRepository irRepository,
            FactRepository factRepository,
            Optional<IRDocumentationLLMService> irDocumentationLLMService) {
        this.irRepository = irRepository;
        this.factRepository = factRepository;
        this.irDocumentationLLMService = irDocumentationLLMService.orElse(null);
    }

    /**
     * すべての IR を指定ディレクトリ配下に Markdown としてエクスポートする。
     *
     * 実際の出力先は <code>outputDir/groups</code> 配下の
     * <code>group-<groupId>.md</code> とする。
     */
    public void exportAll(Path outputDir) throws IOException {
        List<IR> all = irRepository.findAll();
        if (all.isEmpty()) {
            log.info("No IRs found. Nothing to export.");
            return;
        }

        Path groupsDir = outputDir.resolve("groups");
        Files.createDirectories(groupsDir);

        for (IR ir : all) {
            String markdown = renderMarkdown(ir);
            if (irDocumentationLLMService != null) {
                markdown = irDocumentationLLMService.formatIrDocument(ir, markdown);
            }
            String fileName = "group-" + ir.getGroupId() + ".md";
            Path target = groupsDir.resolve(fileName);
            Files.writeString(target, markdown);
            log.info("Exported IR document: {}", target.toAbsolutePath());
        }
    }

    private String renderMarkdown(IR ir) {
        StringBuilder sb = new StringBuilder();

        // タイトル
        sb.append("# ").append(orDefault(ir.getName(), "グループ " + ir.getGroupId())).append("\n\n");
        sb.append("- ID: ").append(ir.getId()).append("\n");
        sb.append("- Group ID: ").append(ir.getGroupId()).append("\n");
        sb.append("- Version: ").append(orDefault(ir.getVersion(), "1.0")).append("\n");
        if (ir.getCreatedAt() != null) {
            sb.append("- Created At: ").append(DATE_TIME_FORMATTER.format(ir.getCreatedAt())).append("\n");
        }
        if (ir.getUpdatedAt() != null) {
            sb.append("- Updated At: ").append(DATE_TIME_FORMATTER.format(ir.getUpdatedAt())).append("\n");
        }
        sb.append("\n");

        // 概要
        sb.append("## 概要\n\n");
        if (ir.getResponsibility() != null && !ir.getResponsibility().isBlank()) {
            sb.append(ir.getResponsibility()).append("\n\n");
        } else {
            sb.append("_このグループの責務はまだ要約されていません。_\n\n");
        }
        if (ir.getBehavior() != null) {
            sb.append("- 振る舞い: ").append(ir.getBehavior()).append("\n");
        }
        if (ir.getIntent() != null) {
            sb.append("- 意図: ").append(ir.getIntent()).append("\n");
        }
        if (ir.getRisks() != null && !ir.getRisks().isEmpty()) {
            sb.append("- リスク:\n");
            for (String r : ir.getRisks()) {
                sb.append("  - ").append(r).append("\n");
            }
        }
        sb.append("\n");

        // 構成要素
        sb.append("## 構成要素 (Components)\n\n");
        List<ComponentInfo> components = ir.getComponents();
        if (components == null || components.isEmpty()) {
            sb.append("_構成要素は記録されていません。_\n\n");
        } else {
            sb.append("| Name | Type | Spring Component Type | Role |\n");
            sb.append("|------|------|-----------------------|------|\n");
            for (ComponentInfo c : components) {
                sb.append("| ")
                        .append(orDefault(c.getName(), ""))
                        .append(" | ")
                        .append(c.getType() != null ? c.getType().name() : "")
                        .append(" | ")
                        .append(c.getSpringComponentType() != null ? c.getSpringComponentType().name() : "")
                        .append(" | ")
                        .append(orDefault(c.getRole(), ""))
                        .append(" |\n");
            }
            sb.append("\n");
        }

        // 外部境界
        sb.append("## 外部境界 (Boundaries)\n\n");
        List<BoundaryInfo> boundaries = ir.getBoundaries();
        if (boundaries == null || boundaries.isEmpty()) {
            sb.append("_外部境界は記録されていません。_\n\n");
        } else {
            for (BoundaryInfo b : boundaries) {
                sb.append("- **Type**: ")
                        .append(b.getType() != null ? b.getType().name() : "")
                        .append(", **Name**: ")
                        .append(orDefault(b.getName(), ""))
                        .append("\n");
                if (b.getOperations() != null && !b.getOperations().isEmpty()) {
                    sb.append("  - Operations: ")
                            .append(String.join(", ", b.getOperations()))
                            .append("\n");
                }
            }
            sb.append("\n");
        }

        // 制約
        sb.append("## 制約 (Constraints)\n\n");
        List<ConstraintInfo> constraints = ir.getConstraints();
        if (constraints == null || constraints.isEmpty()) {
            sb.append("_制約は記録されていません。_\n\n");
        } else {
            for (ConstraintInfo c : constraints) {
                sb.append("- **Type**: ")
                        .append(c.getType() != null ? c.getType().name() : "")
                        .append(", **Scope**: ")
                        .append(orDefault(c.getScope(), ""))
                        .append("\n");
                if (c.getDescription() != null) {
                    sb.append("  - ").append(c.getDescription()).append("\n");
                }
            }
            sb.append("\n");
        }

        // 依存関係
        sb.append("## 依存関係 (Dependencies)\n\n");
        List<DependencyInfo> dependencies = ir.getDependencies();
        if (dependencies == null || dependencies.isEmpty()) {
            sb.append("_他のグループへの依存関係は記録されていません。_\n\n");
        } else {
            for (DependencyInfo d : dependencies) {
                sb.append("- **Target Group ID**: ")
                        .append(orDefault(d.getTargetGroupId(), ""))
                        .append("\n");
                if (d.getDescription() != null) {
                    sb.append("  - ").append(d.getDescription()).append("\n");
                }
            }
            sb.append("\n");
        }

        // 元コード参照
        sb.append("## 元コード参照 (Source Locations)\n\n");
        List<String> factIds = ir.getFactIds();
        if (factIds == null || factIds.isEmpty()) {
            sb.append("_対応する Fact ID は記録されていません。_\n\n");
        } else {
            Set<String> locations = new HashSet<>();
            for (String factId : factIds) {
                Optional<Fact> factOpt = factRepository.findById(factId);
                factOpt.map(Fact::getSourceLocation)
                        .map(this::formatSourceLocation)
                        .ifPresent(locations::add);
            }
            if (locations.isEmpty()) {
                sb.append("_SourceLocation 情報を持つ Fact はありません。_\n\n");
            } else {
                for (String loc : locations.stream().sorted().collect(Collectors.toList())) {
                    sb.append("- ").append(loc).append("\n");
                }
                sb.append("\n");
            }
        }

        // 質問
        sb.append("## 確認すべき質問 (Questions)\n\n");
        List<Question> questions = ir.getQuestions();
        if (questions == null || questions.isEmpty()) {
            sb.append("_LLM による質問はまだ生成されていません。_\n\n");
        } else {
            for (Question q : questions) {
                sb.append("- [")
                        .append(q.getPriority() != null ? q.getPriority().name() : "")
                        .append(" / ")
                        .append(q.getCategory() != null ? q.getCategory().name() : "")
                        .append("] ")
                        .append(q.getText())
                        .append("\n");
            }
            sb.append("\n");
        }

        return sb.toString();
    }

    private String orDefault(String value, String defaultValue) {
        return (value == null || value.isBlank()) ? defaultValue : value;
    }

    private String formatSourceLocation(SourceLocation loc) {
        String file = orDefault(loc.getFilePath(), "<unknown file>");
        String clazz = orDefault(loc.getClassName(), "<unknown class>");
        String method = orDefault(loc.getMethodName(), "<unknown method>");
        String lines = "";
        if (loc.getStartLine() > 0) {
            lines = " (L" + loc.getStartLine();
            if (loc.getEndLine() > 0 && loc.getEndLine() != loc.getStartLine()) {
                lines += "-L" + loc.getEndLine();
            }
            lines += ")";
        }
        return file + " :: " + clazz + "#" + method + lines;
    }
}



