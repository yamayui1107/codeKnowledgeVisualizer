package com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata;

import java.util.List;

import com.ksk.codeKnowledgeVisualizer.domain.valueobject.AnnotationInfo;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.ColumnMapping;

import lombok.Builder;
import lombok.Value;

/**
 * データFactデータ。
 */
@Value
@Builder
public class DataFactData implements FactData {

    String name;
    String type;
    List<AnnotationInfo> annotations;
    boolean isEntity;
    ColumnMapping columnMapping;
}


