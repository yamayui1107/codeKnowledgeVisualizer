package com.ksk.codeKnowledgeVisualizer.application.port.output;

import java.util.List;

import com.ksk.codeKnowledgeVisualizer.domain.valueobject.KnowledgeDocument;

/**
 * 外部ナレッジベース（Dify など）へのドキュメント登録を抽象化するポート。
 */
public interface KnowledgeBasePort {

    /**
     * 単一ドキュメントを登録する。
     */
    void registerDocument(KnowledgeDocument document);

    /**
     * 複数ドキュメントをまとめて登録する。
     *
     * デフォルト実装では registerDocument を逐次呼び出す。
     */
    default void bulkRegister(List<KnowledgeDocument> documents) {
        for (KnowledgeDocument doc : documents) {
            registerDocument(doc);
        }
    }
}




