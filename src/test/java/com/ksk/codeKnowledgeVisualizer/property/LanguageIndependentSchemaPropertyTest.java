package com.ksk.codeKnowledgeVisualizer.property;

import com.ksk.codeKnowledgeVisualizer.domain.entity.ClassifiedFact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactCategory;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactMetadata;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.FactData;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Label;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import org.assertj.core.api.Assertions;

import java.time.LocalDateTime;

/**
 * **Feature: code-knowledge-visualizer, Property 9: Factの言語非依存スキーマ準拠**
 *
 * 言語に依存しない共通スキーマ（id, type, sourceLocation, category）が
 * すべてのFact / ClassifiedFactで必ず満たされることを検証する。
 */
class LanguageIndependentSchemaPropertyTest {

    @Property(tries = 100)
    @Label("**Feature: code-knowledge-visualizer, Property 9: Factの言語非依存スキーマ準拠**")
    void factsAlwaysHaveLanguageIndependentCore(@ForAll("classifiedFacts") ClassifiedFact classifiedFact) {
        Fact fact = classifiedFact.getFact();

        // 共通フィールドの存在
        Assertions.assertThat(fact.getId()).isNotNull().isNotBlank();
        Assertions.assertThat(fact.getType()).isNotNull();
        Assertions.assertThat(fact.getSourceLocation()).isNotNull();
        Assertions.assertThat(classifiedFact.getCategory()).isNotNull();

        // SourceLocation は言語に依存しない情報のみを持つ
        SourceLocation loc = fact.getSourceLocation();
        Assertions.assertThat(loc.getFilePath()).isNotNull().isNotBlank();
        Assertions.assertThat(loc.getStartLine()).isGreaterThanOrEqualTo(1);
        Assertions.assertThat(loc.getEndLine()).isGreaterThanOrEqualTo(loc.getStartLine());

        // 言語固有情報は FactMetadata.language / version に閉じ込める
        FactMetadata metadata = fact.getMetadata();
        Assertions.assertThat(metadata).isNotNull();
        Assertions.assertThat(metadata.getLanguage()).isNotNull().isNotBlank();
        Assertions.assertThat(metadata.getVersion()).isNotNull().isNotBlank();
    }

    @Provide
    Arbitrary<ClassifiedFact> classifiedFacts() {
        Arbitrary<Fact> facts = facts();
        Arbitrary<FactCategory> categories = Arbitraries.of(FactCategory.values());
        Arbitrary<Double> confidence = Arbitraries.doubles().between(0.0, 1.0);

        return Combinators.combine(facts, categories, confidence)
                .as((fact, category, conf) ->
                        ClassifiedFact.builder()
                                .fact(fact)
                                .category(category)
                                .confidence(conf)
                                .build()
                );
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

        return Combinators.combine(ids, types, locations, metadata)
                .as((id, type, loc, meta) ->
                        Fact.builder()
                                .id(id)
                                .type(type)
                                .sourceLocation(loc)
                                .data(new DummyFactData())
                                .metadata(meta)
                                .build()
                );
    }

    @Provide
    Arbitrary<SourceLocation> sourceLocations() {
        Arbitrary<String> filePaths = Arbitraries.strings()
                .withChars("abcdefghijklmnopqrstuvwxyz/_.")
                .ofMinLength(1)
                .ofMaxLength(40)
                .map(p -> p.endsWith(".java") ? p : p + ".java");

        Arbitrary<Integer> startLines = Arbitraries.integers().between(1, 10_000);
        Arbitrary<Integer> lengths = Arbitraries.integers().between(0, 500);

        return Combinators.combine(filePaths, startLines, lengths)
                .as((path, start, len) ->
                        SourceLocation.builder()
                                .filePath(path)
                                .startLine(start)
                                .endLine(start + len)
                                .className("SampleClass")
                                .methodName("sampleMethod")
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
     * テスト用のダミーFactData実装。
     */
    static class DummyFactData implements FactData {
    }
}





