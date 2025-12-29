package com.ksk.codeKnowledgeVisualizer.application.usecase;

import com.ksk.codeKnowledgeVisualizer.domain.entity.IR;

/**
 * IR とベースとなる Markdown を入力として、
 * LLM を用いてドキュメント本文を整形するユースケースインターフェース。
 *
 * 実装は infrastructure 層で {@link com.ksk.codeKnowledgeVisualizer.application.port.output.LLMServicePort}
 * を用いて行う想定。
 */
public interface IRDocumentationLLMService {

    /**
     * IR とベース Markdown を元に、人間が読みやすい Markdown 本文を生成する。
     *
     * 実装側では Fact や SourceLocation といった「事実」は IR/Fact 側をソース・オブ・トゥルースとし、
     * LLM 出力は説明文や章立ての整形に限定すること。
     *
     * @param ir            対象の IR
     * @param baseMarkdown  IRDocumentExporter が生成したベース Markdown
     * @return 整形済み Markdown 本文
     */
    String formatIrDocument(IR ir, String baseMarkdown);
}




