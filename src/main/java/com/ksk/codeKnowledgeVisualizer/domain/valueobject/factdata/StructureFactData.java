package com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata;

import java.util.List;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.AnnotationInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SpringComponentType;

import lombok.Builder;
import lombok.Value;

/**
 * 構造Factデータ。
 */
@Value
@Builder
@JsonDeserialize(builder = StructureFactData.StructureFactDataBuilder.class)
public class StructureFactData implements FactData {

    String name;
    String packageName;
    List<String> modifiers;
    List<AnnotationInfo> annotations;
    String extendsClass;
    List<String> implementsInterfaces;
    SpringComponentType springComponentType;

    @JsonPOJOBuilder(withPrefix = "")
    public static class StructureFactDataBuilder {
    }
}



