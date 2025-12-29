package com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.BoundaryType;

import lombok.Builder;
import lombok.Value;

/**
 * 境界Factデータ。
 */
@Value
@Builder
@JsonDeserialize(builder = BoundaryFactData.BoundaryFactDataBuilder.class)
public class BoundaryFactData implements FactData {

    BoundaryType boundaryType;
    String operation;
    String target;
    String sql;

    @JsonPOJOBuilder(withPrefix = "")
    public static class BoundaryFactDataBuilder {
    }
}



