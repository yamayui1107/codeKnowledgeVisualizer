package com.ksk.codeKnowledgeVisualizer.property;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.ksk.codeKnowledgeVisualizer.domain.entity.ClassifiedFact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.FactGroup;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactCategory;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactMetadata;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.FactData;
import com.ksk.codeKnowledgeVisualizer.infrastructure.grouper.CallGraphBasedGrouper;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Label;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.Combinators;
import org.assertj.core.api.Assertions;

/**
 * **Feature: code-knowledge-visualizer, Property 4: グルーピングの完全性**
 *
 * 任意の ClassifiedFact 集合に対して:
 * - すべてのFactがいずれかのグループに属する
 * - すべてのグループが空でない名称を持つ
 * - グループ間の依存関係は有効なグループIDを参照する
 * ことを検証する。
 */
class GroupingPropertyTest {

    private final CallGraphBasedGrouper grouper = new CallGraphBasedGrouper();

    @Property(tries = 50)
    @Label("**Feature: code-knowledge-visualizer, Property 4: グルーピングの完全性**")
    void allFactsAreGroupedAndDependenciesValid(@ForAll("classifiedFacts") List<ClassifiedFact> facts) {
        List<FactGroup> groups = grouper.group(facts);

        // グループID集合
        Set<String> groupIds = groups.stream()
                .map(FactGroup::getId)
                .collect(Collectors.toSet());

        // 1. すべてのFactがいずれかのグループに属する
        List<Fact> groupedFacts = groups.stream()
                .flatMap(g -> g.getFacts().stream())
                .map(ClassifiedFact::getFact)
                .toList();

        Assertions.assertThat(groupedFacts)
                .containsExactlyInAnyOrderElementsOf(
                        facts.stream().map(ClassifiedFact::getFact).toList()
                );

        // 2. すべてのグループが空でない名称を持つ
        groups.forEach(g ->
                Assertions.assertThat(g.getName())
                        .as("Group name must be non-empty")
                        .isNotNull()
                        .isNotBlank()
        );

        // 3. 依存関係は有効なグループIDのみ
        groups.forEach(g -> {
            g.getDependencies().forEach(dep ->
                    Assertions.assertThat(groupIds)
                            .as("Dependency must refer to a valid group id")
                            .contains(dep)
            );
        });
    }

    @Provide
    Arbitrary<List<ClassifiedFact>> classifiedFacts() {
        return Arbitraries.integers().between(1, 10)
                .flatMap(size -> classifiedFact().list().ofSize(size));
    }

    @Provide
    Arbitrary<ClassifiedFact> classifiedFact() {
        Arbitrary<String> ids = Arbitraries.strings()
                .withChars("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789")
                .ofMinLength(1)
                .ofMaxLength(36);

        Arbitrary<FactType> types = Arbitraries.of(FactType.values());
        Arbitrary<SourceLocation> locations = sourceLocations();
        Arbitrary<FactMetadata> metadata = factMetadata();
        Arbitrary<FactCategory> categories = Arbitraries.of(FactCategory.values());
        Arbitrary<Double> confidence = Arbitraries.doubles().between(0.0, 1.0);

        return Arbitraries.of(DummyFactData.values())
                .flatMap(dummyData ->
                        Combinators.combine(ids, types, locations, metadata, categories, confidence)
                                .as((id, type, loc, meta, cat, conf) -> {
                                    Fact fact = Fact.builder()
                                            .id(id)
                                            .type(type)
                                            .sourceLocation(loc)
                                            .data(dummyData)
                                            .metadata(meta)
                                            .build();
                                    return ClassifiedFact.builder()
                                            .fact(fact)
                                            .category(cat)
                                            .confidence(conf)
                                            .build();
                                })
                );
    }

    @Provide
    Arbitrary<SourceLocation> sourceLocations() {
        return Arbitraries.strings()
                .withChars('A', 'Z')
                .ofMinLength(3)
                .ofMaxLength(8)
                .map(cls ->
                        SourceLocation.builder()
                                .filePath(cls + ".java")
                                .startLine(1)
                                .endLine(1)
                                .className(cls)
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





