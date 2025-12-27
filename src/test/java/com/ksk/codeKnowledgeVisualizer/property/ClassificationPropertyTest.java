package com.ksk.codeKnowledgeVisualizer.property;

import java.time.LocalDateTime;
import com.ksk.codeKnowledgeVisualizer.domain.entity.ClassifiedFact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactMetadata;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.FactData;
import com.ksk.codeKnowledgeVisualizer.infrastructure.classifier.RuleBasedFactClassifier;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Label;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.Combinators;
import org.assertj.core.api.Assertions;

/**
 * **Feature: code-knowledge-visualizer, Property 2: Fact分類の網羅性と確信度**
 *
 * 任意のFactに対して RuleBasedFactClassifier が必ずカテゴリと
 * 0〜1の範囲の確信度を付与することを検証する。
 */
class ClassificationPropertyTest {

    private final RuleBasedFactClassifier classifier = new RuleBasedFactClassifier();

    @Property(tries = 100)
    @Label("**Feature: code-knowledge-visualizer, Property 2: Fact分類の網羅性と確信度**")
    void everyFactGetsCategoryAndConfidence(@ForAll("facts") Fact fact) {
        ClassifiedFact classified = classifier.classifyFact(fact);

        // カテゴリが必ず設定される
        Assertions.assertThat(classified.getCategory())
                .as("Category must not be null")
                .isNotNull();

        // 確信度が 0〜1 の範囲
        double c = classified.getConfidence();
        Assertions.assertThat(c)
                .as("Confidence must be between 0.0 and 1.0")
                .isBetween(0.0, 1.0);
    }

    @Provide
    Arbitrary<Fact> facts() {
        Arbitrary<String> ids = Arbitraries.strings()
                .withChars("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789")
                .ofMinLength(1)
                .ofMaxLength(36);

        Arbitrary<FactType> types = Arbitraries.of(FactType.values());
        Arbitrary<SourceLocation> locations = sourceLocations();
        Arbitrary<FactMetadata> metadata = factMetadata();

        return Arbitraries.of(DummyFactData.values())
                .flatMap(dummyData ->
                        Combinators.combine(ids, types, locations, metadata)
                                .as((id, type, loc, meta) ->
                                        Fact.builder()
                                                .id(id)
                                                .type(type)
                                                .sourceLocation(loc)
                                                .data(dummyData)
                                                .metadata(meta)
                                                .build()
                                )
                );
    }

    @Provide
    Arbitrary<SourceLocation> sourceLocations() {
        return Arbitraries.just(
                SourceLocation.builder()
                        .filePath("Sample.java")
                        .startLine(1)
                        .endLine(1)
                        .className("Sample")
                        .methodName("method")
                        .build()
        );
    }

    @Provide
    Arbitrary<FactMetadata> factMetadata() {
        return Arbitraries.just(
                FactMetadata.builder()
                        .extractedAt(LocalDateTime.of(2020, 1, 1, 0, 0))
                        .language("java")
                        .version("17")
                        .build()
        );
    }

    /**
     * テスト用のダミーFactData。
     * 分類は FactType に基づくため、中身は問わない。
     */
    enum DummyFactData implements FactData {
        INSTANCE
    }
}


