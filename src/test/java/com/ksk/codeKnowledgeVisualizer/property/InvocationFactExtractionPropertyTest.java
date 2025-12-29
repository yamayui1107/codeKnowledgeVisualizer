package com.ksk.codeKnowledgeVisualizer.property;

import java.nio.file.Path;
import java.util.List;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.InvocationFactData;
import com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.parser.extractor.InvocationFactExtractor;
import net.jqwik.api.Label;
import net.jqwik.api.Property;
import org.assertj.core.api.Assertions;

/**
 * **Feature: code-knowledge-visualizer, Property 1: Fact抽出の完全性（呼び出し）**
 *
 * シンプルなメソッド呼び出しコードに対して InvocationFactExtractor が
 * 呼び出し元 / 呼び出し先情報を正しく抽出できることを検証する。
 */
class InvocationFactExtractionPropertyTest {

    private final JavaParser javaParser = new JavaParser();
    private final InvocationFactExtractor extractor = new InvocationFactExtractor();

    @Property(tries = 10)
    @Label("**Feature: code-knowledge-visualizer, Property 1: Fact抽出の完全性（呼び出し）**")
    void methodCallFactsContainCallerAndCallee() {
        String source = """
                package sample;

                public class Sample {
                    public void caller() {
                        callee(1, "x");
                    }

                    public void callee(int n, String s) {
                    }
                }
                """;

        CompilationUnit cu = javaParser.parse(source).getResult()
                .orElseThrow();

        List<Fact> facts = extractor.extract(cu, Path.of("Sample.java"));

        List<Fact> methodCalls = facts.stream()
                .filter(f -> f.getType() == FactType.METHOD_CALL)
                .toList();

        Assertions.assertThat(methodCalls)
                .as("At least one METHOD_CALL fact should be extracted")
                .isNotEmpty();

        for (Fact fact : methodCalls) {
            Assertions.assertThat(fact.getData()).isInstanceOf(InvocationFactData.class);
            InvocationFactData data = (InvocationFactData) fact.getData();

            Assertions.assertThat(data.getCaller().getClassName()).isEqualTo("Sample");
            Assertions.assertThat(data.getCaller().getMethodName()).isEqualTo("caller");
            Assertions.assertThat(data.getCallee().getMethodName()).isEqualTo("callee");
            Assertions.assertThat(data.getArguments()).contains("1", "\"x\"");
        }
    }
}





