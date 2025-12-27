package com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata;

import com.ksk.codeKnowledgeVisualizer.domain.valueobject.BoundaryType;

import lombok.Builder;
import lombok.Value;

/**
 * 境界Factデータ。
 */
@Value
@Builder
public class BoundaryFactData implements FactData {

    BoundaryType boundaryType;
    String operation;
    String target;
    String sql;
}


