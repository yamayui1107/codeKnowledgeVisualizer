package com.ksk.codeKnowledgeVisualizer.application.usecase;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import com.ksk.codeKnowledgeVisualizer.domain.entity.ClassifiedFact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.FactGroup;
import com.ksk.codeKnowledgeVisualizer.domain.entity.IR;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.BoundaryInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.BoundaryType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ComponentInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ComponentType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ConstraintInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.DependencyInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactCategory;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Question;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Summary;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.BoundaryFactData;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.ConstraintFactData;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.StructureFactData;

import org.springframework.stereotype.Component;

/**
 * FactGroup と LLM結果から IR を生成するユースケースクラス。
 *
 * - Factベース情報（components, boundaries, constraints, factIds）の抽出
 * - LLM生成情報（responsibility, behavior, intent, risks）の統合
 */
@Component
public class IRGenerator {

    public IR generate(FactGroup group, Summary summary, String behavior, String intent, List<String> risks, List<Question> questions) {
        LocalDateTime now = LocalDateTime.now();

        List<ComponentInfo> components = extractComponents(group);
        List<BoundaryInfo> boundaries = extractBoundaries(group);
        List<ConstraintInfo> constraints = extractConstraints(group);
        List<DependencyInfo> dependencies = extractDependencies(group);
        List<String> factIds = extractFactIds(group);

        String embeddingText = buildEmbeddingText(summary, behavior, intent, risks, components, boundaries, constraints);

        return IR.builder()
                .id(group.getId())
                .version("1.0")
                .createdAt(now)
                .updatedAt(now)
                .groupId(group.getId())
                .name(group.getName())
                // LLM生成情報
                .responsibility(summary != null ? summary.getText() : null)
                .behavior(behavior)
                .intent(intent)
                .risks(risks != null ? risks : List.of())
                // Factベース情報
                .components(components)
                .boundaries(boundaries)
                .constraints(constraints)
                // 依存関係
                .dependencies(dependencies)
                // 元データ参照
                .factIds(factIds)
                // QA情報
                .questions(questions != null ? questions : List.of())
                .qaEntryIds(new ArrayList<>())
                // RAG用
                .embeddingText(embeddingText)
                .build();
    }

    private List<ComponentInfo> extractComponents(FactGroup group) {
        return group.getFacts().stream()
                .filter(f -> f.getCategory() == FactCategory.STRUCTURE)
                .map(ClassifiedFact::getFact)
                .map(Fact::getData)
                .filter(StructureFactData.class::isInstance)
                .map(StructureFactData.class::cast)
                .map(data -> ComponentInfo.builder()
                        .name(data.getName())
                        .type(toComponentType(data))
                        .role(null)
                        .springComponentType(data.getSpringComponentType())
                        .build())
                .toList();
    }

    private ComponentType toComponentType(StructureFactData data) {
        // 1. Spring アノテーションベースの判定（最優先）
        if (data.getSpringComponentType() != null) {
            switch (data.getSpringComponentType()) {
                case CONTROLLER:
                case REST_CONTROLLER:
                    return ComponentType.CONTROLLER;
                case SERVICE:
                    return ComponentType.SERVICE;
                case REPOSITORY:
                    return ComponentType.REPOSITORY;
                default:
                    // それ以外の Spring コンポーネントは一旦 OTHER として扱う
                    break;
            }
        }

        // 2. クラス名・パッケージ名ベースのヒューリスティック
        String name = data.getName() != null ? data.getName() : "";
        String pkg = data.getPackageName() != null ? data.getPackageName() : "";
        String lowerName = name.toLowerCase();
        String lowerPkg = pkg.toLowerCase();

        // Controller 系
        if (lowerName.endsWith("controller")
                || lowerName.endsWith("resource")
                || lowerName.endsWith("endpoint")
                || lowerPkg.contains(".controller")
                || lowerPkg.contains(".web")
                || lowerPkg.contains(".rest")) {
            return ComponentType.CONTROLLER;
        }

        // Repository / Gateway / Client 系
        if (lowerName.endsWith("repository")
                || lowerName.endsWith("dao")
                || lowerName.endsWith("gateway")
                || lowerName.endsWith("client")
                || lowerPkg.contains(".repository")
                || lowerPkg.contains(".persistence")) {
            return ComponentType.REPOSITORY;
        }

        // Service 系（パッケージに応じて種別を少し細かく）
        if (lowerName.endsWith("service")
                || lowerName.endsWith("usecase")
                || lowerName.endsWith("manager")
                || lowerPkg.contains(".service")
                || lowerPkg.contains(".usecase")) {
            if (lowerPkg.contains(".domain")) {
                return ComponentType.DOMAIN_SERVICE;
            }
            if (lowerPkg.contains(".application")) {
                return ComponentType.APPLICATION_SERVICE;
            }
            return ComponentType.SERVICE;
        }

        // インフラ系（Config や Adapter など）
        if (lowerName.endsWith("config")
                || lowerName.endsWith("adapter")
                || lowerPkg.contains(".infrastructure")
                || lowerPkg.contains(".infra")
                || lowerPkg.contains(".adapter")) {
            return ComponentType.INFRASTRUCTURE;
        }

        // TODO: 将来的に Entity / ValueObject 判定（@Entity やフィールド構造）も追加可能

        return ComponentType.OTHER;
    }

    private List<BoundaryInfo> extractBoundaries(FactGroup group) {
        var byType = group.getFacts().stream()
                .filter(f -> f.getCategory() == FactCategory.BOUNDARY)
                .map(ClassifiedFact::getFact)
                .map(Fact::getData)
                .filter(BoundaryFactData.class::isInstance)
                .map(BoundaryFactData.class::cast)
                .collect(Collectors.groupingBy(BoundaryFactData::getBoundaryType));

        List<BoundaryInfo> result = new ArrayList<>();
        for (var entry : byType.entrySet()) {
            BoundaryType type = entry.getKey();
            List<BoundaryFactData> list = entry.getValue();
            List<String> ops = list.stream()
                    .map(BoundaryFactData::getOperation)
                    .distinct()
                    .toList();
            result.add(BoundaryInfo.builder()
                    .type(type)
                    .name(type.name())
                    .operations(ops)
                    .build());
        }
        return result;
    }

    private List<ConstraintInfo> extractConstraints(FactGroup group) {
        return group.getFacts().stream()
                .filter(f -> f.getCategory() == FactCategory.CONSTRAINT)
                .map(ClassifiedFact::getFact)
                .map(Fact::getData)
                .filter(ConstraintFactData.class::isInstance)
                .map(ConstraintFactData.class::cast)
                .map(data -> ConstraintInfo.builder()
                        .type(data.getConstraintType())
                        .description(null)
                        .scope(data.getScope())
                        .build())
                .toList();
    }

    private List<DependencyInfo> extractDependencies(FactGroup group) {
        return group.getDependencies().stream()
                .map(depId -> DependencyInfo.builder()
                        .targetGroupId(depId)
                        .description(null)
                        .build())
                .toList();
    }

    private List<String> extractFactIds(FactGroup group) {
        return group.getFacts().stream()
                .map(ClassifiedFact::getFact)
                .map(Fact::getId)
                .toList();
    }

    private String buildEmbeddingText(Summary summary,
                                      String behavior,
                                      String intent,
                                      List<String> risks,
                                      List<ComponentInfo> components,
                                      List<BoundaryInfo> boundaries,
                                      List<ConstraintInfo> constraints) {
        StringBuilder sb = new StringBuilder();
        if (summary != null) {
            sb.append(summary.getTitle()).append("\n").append(summary.getText()).append("\n");
        }
        if (behavior != null) {
            sb.append("Behavior: ").append(behavior).append("\n");
        }
        if (intent != null) {
            sb.append("Intent: ").append(intent).append("\n");
        }
        if (risks != null && !risks.isEmpty()) {
            sb.append("Risks: ").append(String.join(", ", risks)).append("\n");
        }
        sb.append("Components: ")
                .append(components.stream().map(ComponentInfo::getName).collect(Collectors.joining(", ")))
                .append("\n");
        sb.append("Boundaries: ")
                .append(boundaries.stream().map(b -> b.getType().name()).collect(Collectors.joining(", ")))
                .append("\n");
        sb.append("Constraints: ")
                .append(constraints.stream().map(c -> c.getType().name()).collect(Collectors.joining(", ")))
                .append("\n");
        return sb.toString();
    }
}


