package com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata;

import java.util.List;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ConstraintType;

import lombok.Builder;
import lombok.Value;

/**
 * 制約Factデータ。
 */
@Value
@Builder
@JsonDeserialize(builder = ConstraintFactData.ConstraintFactDataBuilder.class)
public class ConstraintFactData implements FactData {

    ConstraintType constraintType;
    String scope;
    String propagation;
    List<String> validationRules;
    List<String> exceptionTypes;

    @JsonPOJOBuilder(withPrefix = "")
    public static class ConstraintFactDataBuilder {
    }
}



