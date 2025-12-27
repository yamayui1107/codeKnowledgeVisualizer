package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import java.util.List;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import lombok.Builder;
import lombok.Value;

/**
 * IR内での境界情報。
 */
@Value
@Builder
@JsonDeserialize(builder = BoundaryInfo.BoundaryInfoBuilder.class)
public class BoundaryInfo {

    BoundaryType type;
    String name;
    List<String> operations;

    @JsonPOJOBuilder(withPrefix = "")
    public static class BoundaryInfoBuilder {
    }
}


