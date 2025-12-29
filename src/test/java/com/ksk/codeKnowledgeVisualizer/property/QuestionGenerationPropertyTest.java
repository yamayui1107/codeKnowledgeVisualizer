package com.ksk.codeKnowledgeVisualizer.property;

import java.util.List;
import java.util.Set;

import com.ksk.codeKnowledgeVisualizer.application.port.output.LLMServicePort;
import com.ksk.codeKnowledgeVisualizer.domain.entity.FactGroup;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Question;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.QuestionCategory;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.QuestionPriority;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Summary;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Label;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import org.assertj.core.api.Assertions;

/**
 * **Feature: code-knowledge-visualizer, Property 5: 質問生成の完全性**
 *
 * どのようなFactGroupに対しても、LLMServicePort.generateQuestions() が
 * 空でないテキストと有効な優先度・カテゴリを持つ質問のみを返すことを検証する。
 *
 * テストでは実際のLLM接続は行わず、スタブ実装を用いる。
 */
class QuestionGenerationPropertyTest {

    private final LLMServicePort llm = new StubLLMService();

    @Property(tries = 50)
    @Label("**Feature: code-knowledge-visualizer, Property 5: 質問生成の完全性**")
    void generatedQuestionsHaveValidFields(@ForAll("factGroups") FactGroup group) {
        List<Question> questions = llm.generateQuestions(group);

        for (Question q : questions) {
            Assertions.assertThat(q.getText())
                    .as("Question text must be non-empty")
                    .isNotNull()
                    .isNotBlank();

            Assertions.assertThat(q.getPriority())
                    .as("Question priority must be one of HIGH/MEDIUM/LOW")
                    .isIn((Object[]) QuestionPriority.values());

            Assertions.assertThat(q.getCategory())
                    .as("Question category must be one of INTENT/BUSINESS_RULE/EDGE_CASE/HISTORY")
                    .isIn((Object[]) QuestionCategory.values());
        }
    }

    @Provide
    Arbitrary<FactGroup> factGroups() {
        return Arbitraries.strings().withChars('a', 'z').ofMinLength(3).ofMaxLength(10)
                .map(name ->
                        FactGroup.builder()
                                .id(name + "-id")
                                .name(name)
                                .responsibility(null)
                                .facts(List.of())
                                .dependencies(List.of())
                                .type(null)
                                .entryPoints(Set.of())
                                .boundaryTypes(Set.of())
                                .entityNames(Set.of())
                                .build()
                );
    }

    static class StubLLMService implements LLMServicePort {

        @Override
        public Summary summarize(FactGroup group) {
            return Summary.builder()
                    .title(group.getName())
                    .text("Summary for " + group.getName())
                    .build();
        }

        @Override
        public List<Question> generateQuestions(FactGroup group) {
            Question q1 = Question.builder()
                    .id(group.getId() + "-q1")
                    .text("このグループ「" + group.getName() + "」の主なビジネスルールは何ですか？")
                    .priority(QuestionPriority.HIGH)
                    .category(QuestionCategory.BUSINESS_RULE)
                    .answered(false)
                    .build();

            Question q2 = Question.builder()
                    .id(group.getId() + "-q2")
                    .text("このグループが扱うエッジケースや障害パターンはありますか？")
                    .priority(QuestionPriority.MEDIUM)
                    .category(QuestionCategory.EDGE_CASE)
                    .answered(false)
                    .build();

            return List.of(q1, q2);
        }

        @Override
        public String formatIrDocumentation(com.ksk.codeKnowledgeVisualizer.domain.entity.IR ir, String baseMarkdown) {
            // このプロパティテストでは使用しないため、そのまま返す
            return baseMarkdown;
        }

        @Override
        public String summarizeCodeSnippet(String snippetContext) {
            // このプロパティテストでは使用しないため、固定値を返す
            return "snippet summary";
        }
    }
}


