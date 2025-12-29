package com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.AnnotationInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ColumnMapping;

import lombok.Builder;
import lombok.Value;

/**
 * データFactデータ。
 */
@Value
@Builder
@JsonDeserialize(builder = DataFactData.DataFactDataBuilder.class)
public class DataFactData implements FactData {

    String name;
    String type;
    List<AnnotationInfo> annotations;

    /**
     * JSON 上のプロパティ名は "entity" に固定する。
     * boolean フィールドの Jackson のデフォルト命名規則との不整合を避ける。
     */
    @JsonProperty("entity")
    boolean isEntity;

    ColumnMapping columnMapping;

    @JsonPOJOBuilder(withPrefix = "")
    public static class DataFactDataBuilder {
    }
}



