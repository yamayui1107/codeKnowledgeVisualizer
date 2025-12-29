package com.ksk.codeKnowledgeVisualizer.application.port.output;

import java.util.List;

import com.ksk.codeKnowledgeVisualizer.domain.entity.FactGroup;
import com.ksk.codeKnowledgeVisualizer.domain.entity.IR;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Question;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Summary;

/**
 * LLMサービスに対するポート。
 * FactGroup に対する要約と質問生成を提供する。
 */
public interface LLMServicePort {

    Summary summarize(FactGroup group);

    List<Question> generateQuestions(FactGroup group);

    /**
     * IR とベース Markdown を元に、人間が読みやすい IR ドキュメント本文を生成する。
     *
     * 実装側では Fact / SourceLocation といった「事実」を改変せず、
     * 説明文や章立ての整形に限定して出力を行うこと。
     */
    String formatIrDocumentation(IR ir, String baseMarkdown);

    /**
     * コードスニペット（クラス／メソッド単位）のコンテキスト文字列を入力として、
     * 短い自然言語サマリを生成する。
     *
     * 具体的なプロンプト構築は呼び出し側（CodeSnippetLLMService 実装）で行う。
     */
    String summarizeCodeSnippet(String snippetContext);
}



