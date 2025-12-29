package com.ksk.codeKnowledgeVisualizer.infrastructure.classifier;

import java.util.List;
import java.util.Map;

import com.ksk.codeKnowledgeVisualizer.domain.entity.ClassifiedFact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactCategory;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.DataFactData;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.StructureFactData;

import org.springframework.stereotype.Component;

/**
 * FactType に基づき FactCategory を決定するルールベース分類器。
 */
@Component
public class RuleBasedFactClassifier {

    private static final Map<FactType, FactCategory> TYPE_TO_CATEGORY = Map.ofEntries(
            // 構造
            Map.entry(FactType.PACKAGE, FactCategory.STRUCTURE),
            Map.entry(FactType.CLASS, FactCategory.STRUCTURE),
            Map.entry(FactType.INTERFACE, FactCategory.STRUCTURE),
            Map.entry(FactType.ENUM, FactCategory.STRUCTURE),
            // 呼び出し
            Map.entry(FactType.METHOD_CALL, FactCategory.INVOCATION),
            Map.entry(FactType.CONSTRUCTOR_CALL, FactCategory.INVOCATION),
            Map.entry(FactType.STATIC_CALL, FactCategory.INVOCATION),
            // データ
            Map.entry(FactType.FIELD, FactCategory.DATA),
            Map.entry(FactType.PARAMETER, FactCategory.DATA),
            Map.entry(FactType.RETURN_TYPE, FactCategory.DATA),
            Map.entry(FactType.ENTITY, FactCategory.DATA),
            // 境界
            Map.entry(FactType.JDBC, FactCategory.BOUNDARY),
            Map.entry(FactType.JPA, FactCategory.BOUNDARY),
            Map.entry(FactType.REST_CLIENT, FactCategory.BOUNDARY),
            Map.entry(FactType.FILE_IO, FactCategory.BOUNDARY),
            Map.entry(FactType.MQ, FactCategory.BOUNDARY),
            // 制約
            Map.entry(FactType.TRANSACTION, FactCategory.CONSTRAINT),
            Map.entry(FactType.SYNCHRONIZED, FactCategory.CONSTRAINT),
            Map.entry(FactType.VALIDATION, FactCategory.CONSTRAINT),
            Map.entry(FactType.EXCEPTION, FactCategory.CONSTRAINT)
    );

    public List<ClassifiedFact> classify(List<Fact> facts) {
        return facts.stream()
                .map(this::classifyFact)
                .toList();
    }

    public ClassifiedFact classifyFact(Fact fact) {
        FactCategory category = TYPE_TO_CATEGORY.get(fact.getType());
        double confidence = calculateConfidence(fact, category);

        return ClassifiedFact.builder()
                .fact(fact)
                .category(category)
                .confidence(confidence)
                .build();
    }

    private double calculateConfidence(Fact fact, FactCategory category) {
        // 基本確信度
        double baseConfidence = 0.9;

        // 関連アノテーションを持つ構造/データFactは少し確信度を上げる
        if (hasRelevantAnnotations(fact, category)) {
            return Math.min(1.0, baseConfidence + 0.1);
        }

        return baseConfidence;
    }

    private boolean hasRelevantAnnotations(Fact fact, FactCategory category) {
        if (category == FactCategory.STRUCTURE && fact.getData() instanceof StructureFactData data) {
            return data.getAnnotations() != null && !data.getAnnotations().isEmpty();
        }
        if (category == FactCategory.DATA && fact.getData() instanceof DataFactData data) {
            return data.getAnnotations() != null && !data.getAnnotations().isEmpty();
        }
        return false;
    }
}





