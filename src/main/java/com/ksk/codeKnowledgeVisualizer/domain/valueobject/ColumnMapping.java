package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import lombok.Builder;
import lombok.Value;

/**
 * JPA等のカラムマッピング情報。
 */
@Value
@Builder
@JsonDeserialize(builder = ColumnMapping.ColumnMappingBuilder.class)
public class ColumnMapping {

    String tableName;
    String columnName;
    boolean id;
    boolean nullable;

    @JsonPOJOBuilder(withPrefix = "")
    public static class ColumnMappingBuilder {
    }
}



