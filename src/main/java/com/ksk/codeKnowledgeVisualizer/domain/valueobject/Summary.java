package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import lombok.Builder;
import lombok.Value;

/**
 * LLMが生成する要約結果。
 */
@Value
@Builder
@JsonDeserialize(builder = Summary.SummaryBuilder.class)
public class Summary {

    String title;
    String text;

    @JsonPOJOBuilder(withPrefix = "")
    public static class SummaryBuilder {
    }
}



