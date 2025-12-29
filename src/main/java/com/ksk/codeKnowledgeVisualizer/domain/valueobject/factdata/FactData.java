package com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

/**
 * すべてのFactデータ型のマーカーインターフェース。
 * 言語固有/用途固有のデータはこのインターフェースを実装して表現する。
 *
 * JSON シリアライズ／デシリアライズ時には type フィールドでサブタイプを区別する。
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "kind")
@JsonSubTypes({
        @JsonSubTypes.Type(value = StructureFactData.class, name = "STRUCTURE"),
        @JsonSubTypes.Type(value = InvocationFactData.class, name = "INVOCATION"),
        @JsonSubTypes.Type(value = DataFactData.class, name = "DATA"),
        @JsonSubTypes.Type(value = BoundaryFactData.class, name = "BOUNDARY"),
        @JsonSubTypes.Type(value = ConstraintFactData.class, name = "CONSTRAINT")
})
public interface FactData {
}



