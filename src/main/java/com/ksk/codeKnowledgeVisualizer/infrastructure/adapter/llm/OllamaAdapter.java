package com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.llm;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ksk.codeKnowledgeVisualizer.application.port.output.LLMServicePort;
import com.ksk.codeKnowledgeVisualizer.domain.entity.FactGroup;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Question;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.QuestionCategory;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.QuestionPriority;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Summary;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * Ollama API を用いた LLMServicePort 実装。
 *
 * ※テストでは実際のHTTPコールは行わない前提（プロパティテストではスタブ実装を使用）。
 */
@Component
@ConditionalOnProperty(name = "llm.provider", havingValue = "ollama", matchIfMissing = false)
public class OllamaAdapter implements LLMServicePort {

    private final String baseUrl;
    private final String model;
    private final RestTemplate restTemplate;

    public OllamaAdapter(
            @Value("${llm.ollama.base-url}") String baseUrl,
            @Value("${llm.ollama.model}") String model) {
        this.baseUrl = baseUrl;
        this.model = model;
        this.restTemplate = new RestTemplate();
    }

    @Override
    public Summary summarize(FactGroup group) {
        String prompt = buildSummarizePrompt(group);
        String response = callOllama(prompt);
        return Summary.builder()
                .title(group.getName())
                .text(response)
                .build();
    }

    @Override
    public List<Question> generateQuestions(FactGroup group) {
        String prompt = buildQuestionPrompt(group);
        String response = callOllama(prompt);
        // 現時点ではシンプルに1件の質問として扱う（本番ではJSONパース等に拡張）
        Question q = Question.builder()
                .id(group.getId() + "-q1")
                .text(response)
                .priority(QuestionPriority.MEDIUM)
                .category(QuestionCategory.INTENT)
                .answered(false)
                .build();
        return List.of(q);
    }

    private String callOllama(String prompt) {
        OllamaRequest request = new OllamaRequest(model, prompt, false);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<OllamaRequest> entity = new HttpEntity<>(request, headers);

        ResponseEntity<OllamaResponse> response = restTemplate.postForEntity(
                baseUrl + "/api/generate",
                entity,
                OllamaResponse.class
        );

        OllamaResponse body = response.getBody();
        return body != null ? body.response : "";
    }

    private String buildSummarizePrompt(FactGroup group) {
        return """
                あなたは既存システムの後任エンジニア向けにコードベースの責務を要約するアシスタントです。
                次のFactグループの責務を日本語で簡潔に説明してください。

                グループ名: %s
                エントリーポイント: %s
                境界種別: %s
                エンティティ: %s
                """.formatted(
                group.getName(),
                String.join(",", group.getEntryPoints()),
                String.join(",", group.getBoundaryTypes()),
                String.join(",", group.getEntityNames())
        );
    }

    private String buildQuestionPrompt(FactGroup group) {
        return """
                あなたは既存システムの振る舞いを後任エンジニアが理解するための質問を考えるアシスタントです。
                次のFactグループについて、開発者に確認すべき重要な質問を1つ、日本語で出力してください。

                グループ名: %s
                エントリーポイント: %s
                境界種別: %s
                エンティティ: %s
                """.formatted(
                group.getName(),
                String.join(",", group.getEntryPoints()),
                String.join(",", group.getBoundaryTypes()),
                String.join(",", group.getEntityNames())
        );
    }

    /**
     * Ollama /api/generate POST body
     */
    static class OllamaRequest {
        public final String model;
        public final String prompt;
        public final boolean stream;

        OllamaRequest(String model, String prompt, boolean stream) {
            this.model = model;
            this.prompt = prompt;
            this.stream = stream;
        }
    }

    /**
     * Ollama /api/generate レスポンス（簡略版）
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class OllamaResponse {

        @JsonProperty("response")
        public String response;
    }
}


