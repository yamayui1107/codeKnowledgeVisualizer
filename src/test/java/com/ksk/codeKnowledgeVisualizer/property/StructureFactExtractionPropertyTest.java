package com.ksk.codeKnowledgeVisualizer.property;

import java.nio.file.Path;
import java.util.List;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.StructureFactData;
import com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.parser.extractor.StructureFactExtractor;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Label;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import org.assertj.core.api.Assertions;

/**
 * **Feature: code-knowledge-visualizer, Property 1: Fact抽出の完全性（構造）**
 *
 * 任意のパッケージ名・クラス名から生成したシンプルなJavaクラスに対して、
 * StructureFactExtractor が妥当な構造Factを生成することを検証する。
 */
class StructureFactExtractionPropertyTest {

    private final JavaParser javaParser = new JavaParser();
    private final StructureFactExtractor extractor = new StructureFactExtractor();

    @Property(tries = 50)
    @Label("**Feature: code-knowledge-visualizer, Property 1: Fact抽出の完全性（構造）**")
    void structureFactsHaveValidCoreFields(@ForAll("packageNames") String pkg,
                                           @ForAll("classNames") String className) {
        String source = "package " + pkg + ";\n" +
                "public class " + className + " {}\n";

        CompilationUnit cu = javaParser.parse(source).getResult()
                .orElseThrow();

        List<Fact> facts = extractor.extract(cu, Path.of("Sample.java"));

        // CLASS Fact が少なくとも1つは存在する
        List<Fact> classFacts = facts.stream()
                .filter(f -> f.getType() == FactType.CLASS)
                .toList();

        Assertions.assertThat(classFacts)
                .as("At least one CLASS fact should be extracted")
                .isNotEmpty();

        // 各 CLASS Fact の必須フィールドと StructureFactData を検証
        for (Fact fact : classFacts) {
            Assertions.assertThat(fact.getId()).isNotNull().isNotBlank();
            Assertions.assertThat(fact.getMetadata()).isNotNull();

            SourceLocation loc = fact.getSourceLocation();
            Assertions.assertThat(loc.getFilePath()).isEqualTo("Sample.java");
            Assertions.assertThat(loc.getStartLine()).isGreaterThanOrEqualTo(1);
            Assertions.assertThat(loc.getEndLine()).isGreaterThanOrEqualTo(loc.getStartLine());

            Assertions.assertThat(fact.getData()).isInstanceOf(StructureFactData.class);
            StructureFactData data = (StructureFactData) fact.getData();

            Assertions.assertThat(data.getName()).isEqualTo(className);
            Assertions.assertThat(data.getPackageName()).isEqualTo(pkg);
        }
    }

    @Provide
    Arbitrary<String> packageNames() {
        // シンプルな1セグメントのパッケージ名
        return Arbitraries.strings()
                .withChars('a', 'z')
                .ofMinLength(3)
                .ofMaxLength(10);
    }

    @Provide
    Arbitrary<String> classNames() {
        return Arbitraries.strings()
                .withChars('A', 'Z')
                .ofMinLength(3)
                .ofMaxLength(10);
    }
}


