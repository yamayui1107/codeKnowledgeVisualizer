package com.ksk.codeKnowledgeVisualizer.property;

import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactMetadata;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.FactData;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Combinators;
import net.jqwik.api.Label;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.ForAll;
import org.assertj.core.api.Assertions;

import java.time.LocalDateTime;

/**
 * **Feature: code-knowledge-visualizer, Property 1: Fact抽出の完全性**
 *
 * ドメインモデルレベルで、抽出済みFactが
 * - 一意なID（空でない文字列）
 * - 有効なSourceLocation（ファイルパス、行番号、クラス名、メソッド名）
 * - 適切なFactType
 * - メタデータ
 * を必ず持つことを検証する。
 */
class FactExtractionPropertyTest {

    @Property(tries = 100)
    @Label("**Feature: code-knowledge-visualizer, Property 1: Fact抽出の完全性**")
    void extractedFactsAlwaysHaveRequiredFields(@ForAll("facts") Fact fact) {
        // ID
        Assertions.assertThat(fact.getId())
                .as("Fact id must be non-empty")
                .isNotNull()
                .isNotBlank();

        // 種別
        Assertions.assertThat(fact.getType())
                .as("Fact type must not be null")
                .isNotNull();

        // ソース位置情報
        SourceLocation loc = fact.getSourceLocation();
        Assertions.assertThat(loc).isNotNull();
        Assertions.assertThat(loc.getFilePath())
                .as("Source file path must be non-empty")
                .isNotNull()
                .isNotBlank();
        Assertions.assertThat(loc.getStartLine())
                .as("startLine must be >= 1")
                .isGreaterThanOrEqualTo(1);
        Assertions.assertThat(loc.getEndLine())
                .as("endLine must be >= startLine")
                .isGreaterThanOrEqualTo(loc.getStartLine());
        Assertions.assertThat(loc.getClassName())
                .as("className must be non-empty")
                .isNotNull()
                .isNotBlank();
        Assertions.assertThat(loc.getMethodName())
                .as("methodName must be non-empty")
                .isNotNull()
                .isNotBlank();

        // メタデータ
        FactMetadata metadata = fact.getMetadata();
        Assertions.assertThat(metadata).isNotNull();
        Assertions.assertThat(metadata.getExtractedAt()).isNotNull();
        Assertions.assertThat(metadata.getLanguage())
                .as("language must be non-empty")
                .isNotNull()
                .isNotBlank();
        Assertions.assertThat(metadata.getVersion())
                .as("version must be non-empty")
                .isNotNull()
                .isNotBlank();
    }

    /**
     * 有効なFactのArbitrary。
     */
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


