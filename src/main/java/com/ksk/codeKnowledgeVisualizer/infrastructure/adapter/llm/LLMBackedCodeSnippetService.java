package com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.llm;

import com.ksk.codeKnowledgeVisualizer.application.port.output.LLMServicePort;
import com.ksk.codeKnowledgeVisualizer.application.usecase.CodeSnippetLLMService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * {@link LLMServicePort} を用いてコードスニペットのサマリを生成する実装。
 */
@Component
@ConditionalOnProperty(prefix = "snippet.llm", name = "enabled", havingValue = "true", matchIfMissing = false)
public class LLMBackedCodeSnippetService implements CodeSnippetLLMService {

    private static final Logger log = LoggerFactory.getLogger(LLMBackedCodeSnippetService.class);

    private final LLMServicePort llmServicePort;

    public LLMBackedCodeSnippetService(LLMServicePort llmServicePort) {
        this.llmServicePort = llmServicePort;
    }

    @Override
    public String summarizeSnippet(String fqcn, String code, String groupName, String componentType, String boundaryTypes) {
        String context = buildSnippetContext(fqcn, code, groupName, componentType, boundaryTypes);
        log.debug("Requesting code snippet summary via LLM. fqcn={}", fqcn);
        return llmServicePort.summarizeCodeSnippet(context);
    }

    private String buildSnippetContext(String fqcn, String code, String groupName, String componentType, String boundaryTypes) {
        StringBuilder sb = new StringBuilder();
        sb.append("""
                あなたは既存システムの後任エンジニア向けに、クラス／メソッド単位の短いサマリを書くアシスタントです。
                以下の制約を必ず守ってください。

                - コードに書かれていない事実（フィールド名・メソッド名・パラメータ名など）を捏造しないこと。
                - コードの意図・役割・入出力・副作用を、2〜5行程度で日本語で要約すること。
                - ビジネス要件の推測は控えめにし、主に技術的な振る舞いにフォーカスすること。

                次の情報を元にサマリを書いてください。

                """);
        sb.append("対象: ").append(fqcn).append("\n");
        if (groupName != null && !groupName.isBlank()) {
            sb.append("所属グループ: ").append(groupName).append("\n");
        }
        if (componentType != null && !componentType.isBlank()) {
            sb.append("コンポーネント種別: ").append(componentType).append("\n");
        }
        if (boundaryTypes != null && !boundaryTypes.isBlank()) {
            sb.append("境界種別: ").append(boundaryTypes).append("\n");
        }
        sb.append("\nコード:\n-----\n");
        sb.append(code).append("\n");
        sb.append("-----\n");
        return sb.toString();
    }
}




