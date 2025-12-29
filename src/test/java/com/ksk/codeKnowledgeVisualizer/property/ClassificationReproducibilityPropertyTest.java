package com.ksk.codeKnowledgeVisualizer.property;

import java.time.LocalDateTime;
import java.util.List;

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
 * **Feature: code-knowledge-visualizer, Property 3: 分類の再現可能性（冪等性）**
 *
 * 同一のFact集合に対してRuleBasedFactClassifierを2回適用した場合、
 * 結果が完全に一致することを検証する。
 */
class ClassificationReproducibilityPropertyTest {

    private final RuleBasedFactClassifier classifier = new RuleBasedFactClassifier();

    @Property(tries = 50)
    @Label("**Feature: code-knowledge-visualizer, Property 3: 分類の再現可能性（冪等性）**")
    void classificationIsDeterministic(@ForAll("factLists") List<Fact> facts) {
        List<ClassifiedFact> first = classifier.classify(facts);
        List<ClassifiedFact> second = classifier.classify(facts);

        Assertions.assertThat(first)
                .as("Classification result must be deterministic for the same input")
                .isEqualTo(second);
    }

    @Provide
    Arbitrary<List<Fact>> factLists() {
        return Arbitraries.integers().between(1, 10)
                .flatMap(size -> facts().list().ofSize(size));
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

    enum DummyFactData implements FactData {
        INSTANCE
    }
}





