package com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.MethodReference;

import lombok.Builder;
import lombok.Value;

/**
 * 呼び出しFactデータ。
 */
@Value
@Builder
@JsonDeserialize(builder = InvocationFactData.InvocationFactDataBuilder.class)
public class InvocationFactData implements FactData {

    MethodReference caller;
    MethodReference callee;
    List<String> arguments;

    /**
     * JSON 上のプロパティ名は "static" に固定する。
     * 既存の facts.json との後方互換性を保つため。
     */
    @JsonProperty("static")
    boolean isStatic;

    @JsonPOJOBuilder(withPrefix = "")
    public static class InvocationFactDataBuilder {
    }
}



