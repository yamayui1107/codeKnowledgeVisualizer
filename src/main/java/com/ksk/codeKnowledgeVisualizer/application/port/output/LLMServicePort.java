package com.ksk.codeKnowledgeVisualizer.application.port.output;

import java.util.List;

import com.ksk.codeKnowledgeVisualizer.domain.entity.FactGroup;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Question;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Summary;

/**
 * LLMサービスに対するポート。
 * FactGroup に対する要約と質問生成を提供する。
 */
public interface LLMServicePort {

    Summary summarize(FactGroup group);

    List<Question> generateQuestions(FactGroup group);
}


