package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import lombok.Builder;
import lombok.Value;

/**
 * LLMが生成する要約結果。
 */
@Value
@Builder
public class Summary {

    String title;
    String text;
}


