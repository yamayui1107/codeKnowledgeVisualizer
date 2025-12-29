package com.ksk.codeKnowledgeVisualizer.property;

import java.nio.file.Path;
import java.util.List;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.BoundaryFactData;
import com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.parser.extractor.BoundaryFactExtractor;
import net.jqwik.api.Label;
import net.jqwik.api.Property;
import org.assertj.core.api.Assertions;

/**
 * **Feature: code-knowledge-visualizer, Property 1: Fact抽出の完全性（境界）**
 *
 * JdbcTemplate を用いたシンプルなコードから JDBC 境界Factが抽出されることを検証する。
 */
class BoundaryFactExtractionPropertyTest {

    private final JavaParser javaParser = new JavaParser();
    private final BoundaryFactExtractor extractor = new BoundaryFactExtractor();

    @Property(tries = 5)
    @Label("**Feature: code-knowledge-visualizer, Property 1: Fact抽出の完全性（境界）**")
    void jdbcTemplateCallsProduceJdbcBoundaryFacts() {
        String source = """
                package sample;

                import org.springframework.jdbc.core.JdbcTemplate;

                public class SampleRepository {
                    private final JdbcTemplate jdbcTemplate;

                    public SampleRepository(JdbcTemplate jdbcTemplate) {
                        this.jdbcTemplate = jdbcTemplate;
                    }

                    public void save() {
                        jdbcTemplate.update("INSERT INTO sample(id) VALUES(1)");
                    }
                }
                """;

        CompilationUnit cu = javaParser.parse(source).getResult()
                .orElseThrow();

        List<Fact> facts = extractor.extract(cu, Path.of("SampleRepository.java"));

        List<Fact> jdbcFacts = facts.stream()
                .filter(f -> f.getType() == FactType.JDBC)
                .toList();

        Assertions.assertThat(jdbcFacts)
                .as("At least one JDBC boundary fact should be extracted")
                .isNotEmpty();

        BoundaryFactData data = (BoundaryFactData) jdbcFacts.get(0).getData();
        Assertions.assertThat(data.getOperation()).isEqualTo("update");
        Assertions.assertThat(data.getSql()).contains("INSERT INTO sample");
    }
}





