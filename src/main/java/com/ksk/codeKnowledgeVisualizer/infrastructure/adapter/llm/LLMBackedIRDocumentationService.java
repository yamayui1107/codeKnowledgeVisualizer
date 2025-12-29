package com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.llm;

import com.ksk.codeKnowledgeVisualizer.application.port.output.LLMServicePort;
import com.ksk.codeKnowledgeVisualizer.application.usecase.IRDocumentationLLMService;
import com.ksk.codeKnowledgeVisualizer.domain.entity.IR;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * {@link LLMServicePort} を用いて IR ドキュメントの本文を整形する実装。
 *
 * 現時点ではシンプルに、IR の要約情報とベース Markdown を 1 つのプロンプトにまとめて
 * LLM に渡し、その出力をそのまま Markdown として採用する。
 */
@Component
@ConditionalOnProperty(prefix = "documentation.llm", name = "enabled", havingValue = "true", matchIfMissing = false)
public class LLMBackedIRDocumentationService implements IRDocumentationLLMService {

    private static final Logger log = LoggerFactory.getLogger(LLMBackedIRDocumentationService.class);

    @SuppressWarnings("unused")
    private final LLMServicePort llmServicePort;

    public LLMBackedIRDocumentationService(LLMServicePort llmServicePort) {
        this.llmServicePort = llmServicePort;
    }

    @Override
    public String formatIrDocument(IR ir, String baseMarkdown) {
        log.debug("Formatting IR documentation via LLM. irId={}", ir.getId());
        return llmServicePort.formatIrDocumentation(ir, baseMarkdown);
    }
}


