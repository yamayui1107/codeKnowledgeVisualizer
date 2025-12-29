package com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.knowledge;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ksk.codeKnowledgeVisualizer.application.port.output.KnowledgeBasePort;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.KnowledgeDocument;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * Dify ナレッジベース API に対する KnowledgeBasePort 実装。
 *
 * 本番環境では application.properties / application.yml にて以下を設定する想定:
 * - knowledge.dify.enabled=true
 * - knowledge.dify.base-url=https://api.dify.ai
 * - knowledge.dify.api-key=...
 * - knowledge.dify.knowledge-base-id=...
 */
@Component
@ConditionalOnProperty(prefix = "knowledge.dify", name = "enabled", havingValue = "true", matchIfMissing = false)
public class DifyKnowledgeBaseAdapter implements KnowledgeBasePort {

    private static final Logger log = LoggerFactory.getLogger(DifyKnowledgeBaseAdapter.class);

    private final String baseUrl;
    private final String apiKey;
    private final String knowledgeBaseId;
    private final RestTemplate restTemplate;

    public DifyKnowledgeBaseAdapter(
            @Value("${knowledge.dify.base-url}") String baseUrl,
            @Value("${knowledge.dify.api-key}") String apiKey,
            @Value("${knowledge.dify.knowledge-base-id}") String knowledgeBaseId) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.knowledgeBaseId = knowledgeBaseId;
        this.restTemplate = new RestTemplate();
    }

    @Override
    public void registerDocument(KnowledgeDocument document) {
        // Dify の「データセット（旧ナレッジベース）」API に対してテキストドキュメントを登録する。
        // dataset-XXX 形式の API キーと /v1/datasets/{id}/document/create-by-text を利用。
        String url = String.format("%s/v1/datasets/%s/document/create-by-text", baseUrl, knowledgeBaseId);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);

        DifyDocumentRequest body = new DifyDocumentRequest(
                document.getTitle(),
                document.getContent(),
                /* indexingTechnique */ "high_quality",
                document.getMetadata());

        // デバッグ用: 実際に Dify に送信するリクエスト内容を全文ログに出す
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            String json = objectMapper.writeValueAsString(body);
            log.info("Sending request to Dify. url={}, body={}", url, json);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize DifyDocumentRequest to JSON for logging. title={}", document.getTitle(), e);
        }

        HttpEntity<DifyDocumentRequest> entity = new HttpEntity<>(body, headers);

        try {
            ResponseEntity<DifyDocumentResponse> response =
                    restTemplate.postForEntity(url, entity, DifyDocumentResponse.class);
            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("Registered document to Dify knowledge base. title={}", document.getTitle());
            } else {
                log.warn(
                        "Failed to register document to Dify knowledge base. status={}, title={}",
                        response.getStatusCode(),
                        document.getTitle());
            }
        } catch (Exception e) {
            log.error("Error while registering document to Dify knowledge base. title={}", document.getTitle(), e);
        }
    }

    /**
     * Dify ドキュメント登録 API リクエストボディ（簡略版）。
     */
    static class DifyDocumentRequest {

        @JsonProperty("name")
        public final String name;

        @JsonProperty("text")
        public final String text;

        @JsonProperty("indexing_technique")
        public final String indexingTechnique;

        @JsonProperty("auto_generate_qna")
        public final boolean autoGenerateQna;

        @JsonProperty("metadata")
        public final Map<String, String> metadata;

        @JsonProperty("process_rule")
        public final ProcessRule processRule;

        DifyDocumentRequest(String name, String text, String indexingTechnique, Map<String, String> metadata) {
            this.name = name;
            this.text = text;
            this.indexingTechnique = indexingTechnique;
            this.autoGenerateQna = false; // 質問生成は一旦オフ（必要に応じて拡張）
            this.metadata = metadata;
            // ドキュメント種別（レイヤーA/B/C 等）に応じてチャンクルールを切り替える
            this.processRule = ProcessRule.forMetadata(metadata);
        }
    }

    /**
     * Dify の process_rule フィールド表現。
     *
     * 基本方針:
     * - レイヤーA/B: 段落単位でほどよく分割（separator="\n\n", max_tokens=1024）
     * - レイヤーC: ほぼ 1 ドキュメント=1 チャンク（separator に滅多に現れない文字列, max_tokens=4096）
     */
    static class ProcessRule {

        @JsonProperty("mode")
        public final String mode;

        @JsonProperty("rules")
        public final Rules rules;

        ProcessRule(String mode, Rules rules) {
            this.mode = mode;
            this.rules = rules;
        }

        /**
         * メタデータ (layer, kind など) を見てチャンクルールを決定する。
         */
        static ProcessRule forMetadata(Map<String, String> metadata) {
            String layer = metadata != null ? metadata.getOrDefault("layer", "") : "";

            // レイヤーC: スニペット系ドキュメントは基本的に 1 ドキュメント=1 チャンクにしたい
            if ("C".equalsIgnoreCase(layer)) {
                // separator はほぼ出現しない特殊な文字列にして、max_tokens を大きめに取る
                return new ProcessRule(
                        "custom",
                        new Rules(
                                new Object[] {},
                                new Segmentation("§§§__NO_SPLIT__§§§", 4096)));
            }

            // レイヤーB: 索引 (classes.md / flows.md) は段落ごとに軽く分割
            if ("B".equalsIgnoreCase(layer)) {
                return new ProcessRule("custom", new Rules(new Object[] {}, new Segmentation("\n\n", 1024)));
            }

            // レイヤーA その他: 既定の段落分割
            return new ProcessRule("custom", new Rules(new Object[] {}, new Segmentation("\n\n", 1024)));
        }
    }

    static class Rules {

        @JsonProperty("pre_processing_rules")
        public final Object[] preProcessingRules;

        @JsonProperty("segmentation")
        public final Segmentation segmentation;

        Rules(Object[] preProcessingRules, Segmentation segmentation) {
            this.preProcessingRules = preProcessingRules;
            this.segmentation = segmentation;
        }
    }

    static class Segmentation {

        @JsonProperty("separator")
        public final String separator;

        @JsonProperty("max_tokens")
        public final int maxTokens;

        Segmentation(String separator, int maxTokens) {
            this.separator = separator;
            this.maxTokens = maxTokens;
        }
    }

    /**
     * Dify ドキュメント登録 API レスポンス（簡略版）。
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class DifyDocumentResponse {

        @JsonProperty("id")
        public String id;
    }
}


