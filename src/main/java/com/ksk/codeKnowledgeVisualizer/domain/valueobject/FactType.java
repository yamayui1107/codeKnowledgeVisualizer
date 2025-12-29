package com.ksk.codeKnowledgeVisualizer.domain.valueobject;

/**
 * Fact種別を表す列挙型。
 * 設計ドキュメント「Fact型定義」に対応。
 */
public enum FactType {
    // 構造
    PACKAGE,
    CLASS,
    INTERFACE,
    ENUM,
    // 呼び出し
    METHOD_CALL,
    CONSTRUCTOR_CALL,
    STATIC_CALL,
    // データ
    FIELD,
    PARAMETER,
    RETURN_TYPE,
    ENTITY,
    // 境界
    JDBC,
    JPA,
    REST_CLIENT,
    FILE_IO,
    MQ,
    // 制約
    TRANSACTION,
    SYNCHRONIZED,
    VALIDATION,
    EXCEPTION
}





