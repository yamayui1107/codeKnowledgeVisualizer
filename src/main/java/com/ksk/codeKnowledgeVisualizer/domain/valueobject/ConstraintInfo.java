package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import lombok.Builder;
import lombok.Value;

/**
 * IR内での制約情報。
 */
@Value
@Builder
@JsonDeserialize(builder = ConstraintInfo.ConstraintInfoBuilder.class)
public class ConstraintInfo {

    ConstraintType type;
    String description;
    String scope;

    @JsonPOJOBuilder(withPrefix = "")
    public static class ConstraintInfoBuilder {
    }
}


