package com.ksk.codeKnowledgeVisualizer.property;

import java.nio.file.Path;
import java.util.List;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ConstraintType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.ConstraintFactData;
import com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.parser.extractor.ConstraintFactExtractor;
import net.jqwik.api.Label;
import net.jqwik.api.Property;
import org.assertj.core.api.Assertions;

/**
 * **Feature: code-knowledge-visualizer, Property 1: Fact抽出の完全性（制約）**
 *
 * @Transactional と try-catch を含むシンプルなコードから
 * TRANSACTION / EXCEPTION 制約Factが抽出されることを検証する。
 */
class ConstraintFactExtractionPropertyTest {

    private final JavaParser javaParser = new JavaParser();
    private final ConstraintFactExtractor extractor = new ConstraintFactExtractor();

    @Property(tries = 5)
    @Label("**Feature: code-knowledge-visualizer, Property 1: Fact抽出の完全性（制約）**")
    void transactionalAndTryCatchProduceConstraintFacts() {
        String source = """
                package sample;

                @interface Transactional {
                    String propagation() default "";
                }

                public class SampleService {

                    @Transactional(propagation = "REQUIRED")
                    public void doSomething() {
                        try {
                            risky();
                        } catch (IllegalArgumentException e) {
                        }
                    }

                    private void risky() {}
                }
                """;

        CompilationUnit cu = javaParser.parse(source).getResult()
                .orElseThrow();

        List<Fact> facts = extractor.extract(cu, Path.of("SampleService.java"));

        List<ConstraintFactData> transactionFacts = facts.stream()
                .filter(f -> f.getType() == FactType.TRANSACTION)
                .map(Fact::getData)
                .filter(ConstraintFactData.class::isInstance)
                .map(ConstraintFactData.class::cast)
                .toList();

        List<ConstraintFactData> exceptionFacts = facts.stream()
                .filter(f -> f.getType() == FactType.EXCEPTION)
                .map(Fact::getData)
                .filter(ConstraintFactData.class::isInstance)
                .map(ConstraintFactData.class::cast)
                .toList();

        Assertions.assertThat(transactionFacts)
                .as("At least one TRANSACTION constraint fact should be extracted")
                .isNotEmpty();
        Assertions.assertThat(exceptionFacts)
                .as("At least one EXCEPTION constraint fact should be extracted")
                .isNotEmpty();

        ConstraintFactData tx = transactionFacts.get(0);
        Assertions.assertThat(tx.getConstraintType()).isEqualTo(ConstraintType.TRANSACTION);
        Assertions.assertThat(tx.getScope()).isEqualTo("doSomething");
        Assertions.assertThat(tx.getPropagation()).contains("REQUIRED");

        ConstraintFactData ex = exceptionFacts.get(0);
        Assertions.assertThat(ex.getConstraintType()).isEqualTo(ConstraintType.EXCEPTION);
        Assertions.assertThat(ex.getExceptionTypes()).contains("IllegalArgumentException");
    }
}





