package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import lombok.Builder;
import lombok.Value;

/**
 * IRに紐づく質問情報。
 */
@Value
@Builder
@JsonDeserialize(builder = Question.QuestionBuilder.class)
public class Question {

    String id;
    String text;
    QuestionPriority priority;
    QuestionCategory category;
    boolean answered;

    @JsonPOJOBuilder(withPrefix = "")
    public static class QuestionBuilder {
    }
}


