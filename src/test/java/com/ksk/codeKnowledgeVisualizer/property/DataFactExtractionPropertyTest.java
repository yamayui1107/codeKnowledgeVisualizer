package com.ksk.codeKnowledgeVisualizer.property;

import java.nio.file.Path;
import java.util.List;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.DataFactData;
import com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.parser.extractor.DataFactExtractor;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Label;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import org.assertj.core.api.Assertions;

/**
 * **Feature: code-knowledge-visualizer, Property 1: Fact抽出の完全性（データ）**
 *
 * ランダムなフィールド名を持つシンプルなクラスに対して DataFactExtractor が
 * FIELD Fact を正しく抽出することを検証する。
 */
class DataFactExtractionPropertyTest {

    private final JavaParser javaParser = new JavaParser();
    private final DataFactExtractor extractor = new DataFactExtractor();

    @Property(tries = 50)
    @Label("**Feature: code-knowledge-visualizer, Property 1: Fact抽出の完全性（データ）**")
    void fieldFactsContainNameAndType(@ForAll("fieldNames") String fieldName) {
        String source = "package sample;\n" +
                "public class Sample {\n" +
                "  private int " + fieldName + ";\n" +
                "}\n";

        CompilationUnit cu = javaParser.parse(source).getResult()
                .orElseThrow();

        List<Fact> facts = extractor.extract(cu, Path.of("Sample.java"));

        List<Fact> fieldFacts = facts.stream()
                .filter(f -> f.getType() == FactType.FIELD)
                .toList();

        Assertions.assertThat(fieldFacts)
                .as("At least one FIELD fact should be extracted")
                .isNotEmpty();

        // 同じフィールド名を持つFactが存在すること
        boolean matched = fieldFacts.stream()
                .map(Fact::getData)
                .filter(DataFactData.class::isInstance)
                .map(DataFactData.class::cast)
                .anyMatch(d -> d.getName().equals(fieldName) && d.getType().equals("int"));

        Assertions.assertThat(matched)
                .as("Extracted DataFactData should contain the field with given name and type")
                .isTrue();
    }

    @Provide
    Arbitrary<String> fieldNames() {
        return Arbitraries.strings()
                .withChars('a', 'z')
                .ofMinLength(3)
                .ofMaxLength(10);
    }
}





