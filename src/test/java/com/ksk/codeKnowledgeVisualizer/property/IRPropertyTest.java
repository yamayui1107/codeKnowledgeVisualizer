package com.ksk.codeKnowledgeVisualizer.property;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.ksk.codeKnowledgeVisualizer.application.usecase.IRGenerator;
import com.ksk.codeKnowledgeVisualizer.domain.entity.ClassifiedFact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.FactGroup;
import com.ksk.codeKnowledgeVisualizer.domain.entity.IR;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.BoundaryInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.BoundaryType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ComponentInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ComponentType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ConstraintInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ConstraintType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.DependencyInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactMetadata;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Question;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.QuestionCategory;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.QuestionPriority;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Summary;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.StructureFactData;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Label;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import org.assertj.core.api.Assertions;

/**
 * IR に関する Property 6/7/8 のテスト。
 */
class IRPropertyTest {

    private final IRGenerator irGenerator = new IRGenerator();
    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    /**
     * Property 6: Factと解釈の分離
     *
     * IRGenerator が生成する IR について、
     * - LLM解釈フィールド（responsibility, behavior, intent, risks）
     * - Factベースフィールド（components, boundaries, constraints, factIds）
     * がそれぞれ別フィールドとして保持されていることを確認する。
     */
    @Property(tries = 20)
    @Label("**Feature: code-knowledge-visualizer, Property 6: Factと解釈の分離**")
    void factAndInterpretationAreStoredSeparately(@ForAll("factGroupsForIR") FactGroup group) {
        Summary summary = Summary.builder()
                .title(group.getName())
                .text("Responsibility of " + group.getName())
                .build();
        String behavior = "Some behavior";
        String intent = "Some intent";
        List<String> risks = List.of("Risk1", "Risk2");
        List<Question> questions = List.of(
                Question.builder()
                        .id("q1")
                        .text("question")
                        .priority(QuestionPriority.MEDIUM)
                        .category(QuestionCategory.INTENT)
                        .answered(false)
                        .build()
        );

        IR ir = irGenerator.generate(group, summary, behavior, intent, risks, questions);

        // LLM解釈フィールドが存在し、Factベースフィールドとは別のアクセサで取得できる
        Assertions.assertThat(ir.getResponsibility()).isNotNull();
        Assertions.assertThat(ir.getComponents()).isNotNull();
        Assertions.assertThat(ir.getBoundaries()).isNotNull();
        Assertions.assertThat(ir.getConstraints()).isNotNull();

        // 事実情報（componentsなど）には LLMテキストが直接埋め込まれていない
        String llmText = ir.getResponsibility() + behavior + intent;
        String componentsText = ir.getComponents().toString();
        Assertions.assertThat(componentsText).doesNotContain(llmText);
    }

    /**
     * Property 7: IRの完全性
     *
     * 任意のIRについて、必須フィールドが欠損していないことを確認する。
     */
    @Property(tries = 50)
    @Label("**Feature: code-knowledge-visualizer, Property 7: IRの完全性**")
    void irHasAllRequiredFields(@ForAll("irs") IR ir) {
        Assertions.assertThat(ir.getResponsibility()).isNotNull();
        Assertions.assertThat(ir.getBehavior()).isNotNull();
        Assertions.assertThat(ir.getIntent()).isNotNull();
        Assertions.assertThat(ir.getRisks()).isNotNull();
        Assertions.assertThat(ir.getComponents()).isNotNull();
        Assertions.assertThat(ir.getBoundaries()).isNotNull();
        Assertions.assertThat(ir.getConstraints()).isNotNull();
        Assertions.assertThat(ir.getFactIds()).isNotNull();
    }

    /**
     * Property 8: IRシリアライズのラウンドトリップ
     *
     * IR を JSON シリアライズしてからデシリアライズしても
     * 元と等価であることを確認する。
     */
    @Property(tries = 30)
    @Label("**Feature: code-knowledge-visualizer, Property 8: IRシリアライズのラウンドトリップ**")
    void irSerializationRoundTrip(@ForAll("irs") IR ir) throws Exception {
        String json = mapper.writeValueAsString(ir);
        IR restored = mapper.readValue(json, IR.class);

        Assertions.assertThat(restored)
                .as("IR must be equal after JSON round-trip")
                .isEqualTo(ir);
    }

    @Provide
    Arbitrary<FactGroup> factGroupsForIR() {
        // シンプルな構造Factだけを含む FactGroup を生成
        return Arbitraries.strings().withChars('A', 'Z').ofMinLength(3).ofMaxLength(8)
                .map(name -> {
                    Fact fact = Fact.builder()
                            .id(name + "-Fact")
                            .type(FactType.CLASS)
                            .sourceLocation(SourceLocation.builder()
                                    .filePath(name + ".java")
                                    .startLine(1)
                                    .endLine(10)
                                    .className(name)
                                    .methodName("method")
                                    .build())
                            .data(StructureFactData.builder()
                                    .name(name)
                                    .packageName("sample")
                                    .modifiers(List.of("public"))
                                    .annotations(List.of())
                                    .extendsClass(null)
                                    .implementsInterfaces(List.of())
                                    .springComponentType(null)
                                    .build())
                            .metadata(FactMetadata.builder()
                                    .extractedAt(LocalDateTime.now())
                                    .language("java")
                                    .version("17")
                                    .build())
                            .build();
                    ClassifiedFact cf = ClassifiedFact.builder()
                            .fact(fact)
                            .category(com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactCategory.STRUCTURE)
                            .confidence(1.0)
                            .build();
                    return FactGroup.builder()
                            .id(name + "-group")
                            .name(name + "処理")
                            .responsibility(null)
                            .facts(List.of(cf))
                            .dependencies(List.of())
                            .type(com.ksk.codeKnowledgeVisualizer.domain.valueobject.GroupType.BUSINESS_FLOW)
                            .entryPoints(Set.of(name))
                            .boundaryTypes(Set.of())
                            .entityNames(Set.of())
                            .build();
                });
    }

    @Provide
    Arbitrary<IR> irs() {
        return Arbitraries.strings().alpha().ofMinLength(3).ofMaxLength(8)
                .map(name ->
                        IR.builder()
                                .id(name + "-ir")
                                .version("1.0")
                                .createdAt(LocalDateTime.of(2020, 1, 1, 0, 0))
                                .updatedAt(LocalDateTime.of(2020, 1, 1, 0, 0))
                                .groupId(name + "-group")
                                .name(name)
                                .responsibility("resp-" + name)
                                .behavior("behavior-" + name)
                                .intent("intent-" + name)
                                .risks(List.of("risk1", "risk2"))
                                .components(List.of(
                                        ComponentInfo.builder()
                                                .name(name + "Comp")
                                                .type(ComponentType.SERVICE)
                                                .role(null)
                                                .springComponentType(null)
                                                .build()))
                                .boundaries(List.of(
                                        BoundaryInfo.builder()
                                                .type(BoundaryType.JDBC)
                                                .name("JDBC")
                                                .operations(List.of("op"))
                                                .build()))
                                .constraints(List.of(
                                        ConstraintInfo.builder()
                                                .type(ConstraintType.TRANSACTION)
                                                .description(null)
                                                .scope("scope")
                                                .build()))
                                .dependencies(List.of(
                                        DependencyInfo.builder()
                                                .targetGroupId("other")
                                                .description(null)
                                                .build()))
                                .factIds(List.of("fact1", "fact2"))
                                .questions(List.of(
                                        Question.builder()
                                                .id("q1")
                                                .text("text")
                                                .priority(QuestionPriority.HIGH)
                                                .category(QuestionCategory.INTENT)
                                                .answered(false)
                                                .build()))
                                .qaEntryIds(List.of())
                                .embeddingText("embed")
                                .build()
                );
    }
}


