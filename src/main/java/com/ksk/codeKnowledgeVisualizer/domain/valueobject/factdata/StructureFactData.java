package com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata;

import java.util.List;

import com.ksk.codeKnowledgeVisualizer.domain.valueobject.AnnotationInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SpringComponentType;

import lombok.Builder;
import lombok.Value;

/**
 * 構造Factデータ。
 */
@Value
@Builder
public class StructureFactData implements FactData {

    String name;
    String packageName;
    List<String> modifiers;
    List<AnnotationInfo> annotations;
    String extendsClass;
    List<String> implementsInterfaces;
    SpringComponentType springComponentType;
}


