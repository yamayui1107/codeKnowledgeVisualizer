package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

/**
 * Factグループの種別。
 */
public enum GroupType {
    BUSINESS_FLOW,      // ビジネスフロー（Controller起点）
    BATCH_PROCESS,      // バッチ処理（Scheduled起点）
    EVENT_HANDLER,      // イベントハンドラ（Listener起点）
    SHARED_SERVICE,     // 共有サービス（複数から呼ばれる）
    DATA_ACCESS         // データアクセス（Repository）
}





