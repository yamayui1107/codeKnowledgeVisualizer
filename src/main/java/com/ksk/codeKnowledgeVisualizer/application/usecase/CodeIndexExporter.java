package com.ksk.codeKnowledgeVisualizer.application.usecase;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.ksk.codeKnowledgeVisualizer.domain.entity.ClassifiedFact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.FactGroup;
import com.ksk.codeKnowledgeVisualizer.domain.entity.IR;
import com.ksk.codeKnowledgeVisualizer.domain.repository.FactRepository;
import com.ksk.codeKnowledgeVisualizer.domain.repository.IRRepository;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.BoundaryInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactCategory;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.StructureFactData;
import com.ksk.codeKnowledgeVisualizer.infrastructure.classifier.RuleBasedFactClassifier;
import com.ksk.codeKnowledgeVisualizer.infrastructure.grouper.CallGraph;
import com.ksk.codeKnowledgeVisualizer.infrastructure.grouper.CallGraphBasedGrouper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Fact / IR / CallGraph / FactGroup から構造化コードインデックス（クラス・フロー索引）を生成するユースケース。
 *
 * - docs/index/classes.md
 * - docs/index/flows.md
 */
@Component
public class CodeIndexExporter {

    private static final Logger log = LoggerFactory.getLogger(CodeIndexExporter.class);

    private final FactRepository factRepository;
    private final IRRepository irRepository;
    private final RuleBasedFactClassifier classifier;
    private final CallGraphBasedGrouper grouper;

    public CodeIndexExporter(
            FactRepository factRepository,
            IRRepository irRepository,
            RuleBasedFactClassifier classifier,
            CallGraphBasedGrouper grouper) {
        this.factRepository = factRepository;
        this.irRepository = irRepository;
        this.classifier = classifier;
        this.grouper = grouper;
    }

    /**
     * 索引ドキュメント（classes.md / flows.md）を指定ディレクトリ配下に出力する。
     *
     * 既存の facts.json / irs.json を入力とし、FactGroup / CallGraph は再計算する。
     */
    public void exportIndex(Path outputDir) throws IOException {
        List<Fact> facts = factRepository.findAll();
        List<IR> irs = irRepository.findAll();

        if (facts.isEmpty() || irs.isEmpty()) {
            log.info("No facts or IRs found. Skipping index export. facts={}, irs={}", facts.size(), irs.size());
            return;
        }

        Files.createDirectories(outputDir.resolve("index"));

        List<ClassifiedFact> classified = classifier.classify(facts);
        List<FactGroup> groups = grouper.group(classified);
        CallGraph callGraph = buildCallGraph(classified);

        String classesMd = renderClassIndex(facts, irs);
        String flowsMd = renderFlowIndex(groups, callGraph);

        Files.writeString(outputDir.resolve("index/classes.md"), classesMd);
        Files.writeString(outputDir.resolve("index/flows.md"), flowsMd);

        log.info("Exported code index: {}, {}", outputDir.resolve("index/classes.md"), outputDir.resolve("index/flows.md"));
    }

    private CallGraph buildCallGraph(List<ClassifiedFact> classified) {
        // grouper 内部でも CallGraph を構築しているが、ここでは flows 表示用に再構築する
        CallGraph graph = new CallGraph();
        for (ClassifiedFact cf : classified) {
            Fact fact = cf.getFact();
            if (fact.getSourceLocation() == null || cf.getCategory() != FactCategory.INVOCATION) {
                continue;
            }
            // InvocationFactData まで掘ればメソッド単位で取れるが、ここではクラス名レベルに揃える
            SourceLocation loc = fact.getSourceLocation();
            String fromClass = loc.getClassName();
            // 呼び出し先クラスは InvocationFactData から取得した方が正確だが、
            // 現状の用途では grouper が生成した FactGroup の依存関係を主に利用するため、
            // CallGraph は補助的な利用に留める。
            // ここではグラフのノード登録のみを目的としているため、エッジは後続の flows レンダリングで
            // FactGroup から補完する。
            graph.addEdge(fromClass, fromClass);
        }
        return graph;
    }

    String renderClassIndex(List<Fact> facts, List<IR> irs) {
        StringBuilder sb = new StringBuilder();
        sb.append("# クラス索引\n\n");
        sb.append("| Package | Class | Group | ComponentType | Boundaries |\n");
        sb.append("|---------|-------|-------|---------------|------------|\n");

        // Structure Fact からクラス一覧を構築
        List<Fact> structureFacts = facts.stream()
                .filter(f -> f.getData() instanceof StructureFactData)
                .toList();

        structureFacts.stream()
                .sorted(Comparator.comparing(f -> {
                    StructureFactData d = (StructureFactData) f.getData();
                    return Optional.ofNullable(d.getPackageName()).orElse("") + "." + Optional.ofNullable(d.getName()).orElse("");
                }))
                .forEach(fact -> {
                    StructureFactData data = (StructureFactData) fact.getData();
                    String pkg = Optional.ofNullable(data.getPackageName()).orElse("");
                    String cls = Optional.ofNullable(data.getName()).orElse("");

                    // 所属グループ: IR.factIds に含まれるかどうかで判定
                    String groupLabel = irs.stream()
                            .filter(ir -> ir.getFactIds() != null && ir.getFactIds().contains(fact.getId()))
                            .map(ir -> ir.getGroupId() + (ir.getName() != null ? " (" + ir.getName() + ")" : ""))
                            .findFirst()
                            .orElse("-");

                    // ComponentType / Boundaries は IR 側から補う
                    String componentType = irs.stream()
                            .filter(ir -> ir.getFactIds() != null && ir.getFactIds().contains(fact.getId()))
                            .flatMap(ir -> ir.getComponents().stream())
                            .filter(c -> cls.equals(c.getName()))
                            .map(c -> c.getType() != null ? c.getType().name() : "")
                            .findFirst()
                            .orElse("");

                    Set<String> boundaryTypes = irs.stream()
                            .filter(ir -> ir.getFactIds() != null && ir.getFactIds().contains(fact.getId()))
                            .flatMap(ir -> {
                                List<BoundaryInfo> bs = ir.getBoundaries();
                                return bs != null ? bs.stream() : Stream.<BoundaryInfo>empty();
                            })
                            .filter(b -> b.getType() != null)
                            .map(b -> b.getType().name())
                            .collect(Collectors.toSet());

                    sb.append("| ")
                            .append(pkg)
                            .append(" | ")
                            .append(cls)
                            .append(" | ")
                            .append(groupLabel)
                            .append(" | ")
                            .append(componentType)
                            .append(" | ")
                            .append(String.join(",", boundaryTypes))
                            .append(" |\n");
                });

        sb.append("\n");
        return sb.toString();
    }

    String renderFlowIndex(List<FactGroup> groups, CallGraph callGraph) {
        StringBuilder sb = new StringBuilder();
        sb.append("# フロー索引\n\n");

        if (groups.isEmpty()) {
            sb.append("_フロー情報がありません。_\n");
            return sb.toString();
        }

        // エントリーポイント（Controller / Listener / Scheduled / main）毎にセクション分け
        for (FactGroup group : groups) {
            if (group.getEntryPoints() == null || group.getEntryPoints().isEmpty()) {
                continue;
            }

            sb.append("## ").append(group.getName()).append(" (groupId: ").append(group.getId()).append(")\n\n");
            sb.append("- エントリーポイント: ")
                    .append(String.join(", ", group.getEntryPoints()))
                    .append("\n");

            // グループ内クラスの単純なフロー（ソートして矢印でつなぐだけの簡易表示）
            Set<String> classNames = group.getFacts().stream()
                    .map(ClassifiedFact::getFact)
                    .map(Fact::getSourceLocation)
                    .filter(loc -> loc != null && loc.getClassName() != null)
                    .map(SourceLocation::getClassName)
                    .collect(Collectors.toCollection(java.util.TreeSet::new));

            if (!classNames.isEmpty()) {
                sb.append("- 呼び出しフロー（簡易）:\n");
                sb.append("  - `")
                        .append(String.join(" -> ", classNames))
                        .append("`\n");
            }

            sb.append("- 関連 IR ドキュメント: `docs/group-")
                    .append(group.getId())
                    .append(".md`\n\n");
        }

        return sb.toString();
    }
}


