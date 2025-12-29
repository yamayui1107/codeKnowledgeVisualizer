package com.ksk.codeKnowledgeVisualizer.domain.entity;

import java.util.List;
import java.util.Set;

import com.ksk.codeKnowledgeVisualizer.domain.valueobject.GroupType;

import lombok.Builder;
import lombok.Value;

/**
 * グルーピング結果を表すエンティティ。
 */
@Value
@Builder
public class FactGroup {

    String id;
    String name;                    // グループ名称（例：「注文処理」）
    String responsibility;          // 責務の説明（LLMで生成）
    List<ClassifiedFact> facts;     // グループに属するFact
    List<String> dependencies;      // 依存するグループID
    GroupType type;                 // グループ種別

    // メタ情報
    Set<String> entryPoints;        // エントリーポイントクラス
    Set<String> boundaryTypes;      // 含まれる境界種別
    Set<String> entityNames;        // 含まれるEntity名
}





