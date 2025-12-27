# Requirements Document

## Introduction

本システムは、Javaソースコードの静的解析によって得られる「事実（Fact）」と、人・AIが補完する「意味・意図」を分離・統合し、属人化したシステム知識を可視化・継承可能にするナレッジ基盤である。設計書が存在しないレガシーJavaシステムにおいて、後任者が「何を聞けばいいか」を明確にし、引き継ぎを効率化することを目的とする。初期ターゲットはJava言語とし、将来的に他言語への拡張を想定した設計とする。

## Glossary

- **Fact**: 静的解析によって得られる嘘のない事実情報
- **構造Fact**: パッケージ/クラス/インターフェース/列挙型の構成に関する事実
- **呼び出しFact**: メソッド呼び出し・コンストラクタ呼び出し・イベント発火の関係に関する事実
- **データFact**: DTO/Entity/JPAアノテーション/フィールド定義/データ受け渡しに関する事実
- **境界Fact**: JDBC/JPA/REST API/ファイルI/O/JMS・Kafkaなど外部システムとの接点に関する事実
- **制約Fact**: @Transactional/synchronized/Bean Validation/try-catch構造に関する事実
- **IR (Intermediate Representation)**: 中間表現。Factと意味づけを統合した構造化データ
- **RAG (Retrieval-Augmented Generation)**: 検索拡張生成。IRをナレッジとして活用する仕組み
- **QA登録機構**: AIが生成した質問に人が回答し、知識を蓄積する仕組み
- **AST (Abstract Syntax Tree)**: 抽象構文木。Javaソースコードの構文解析結果

## Requirements

### Requirement 1: Java静的解析によるFact抽出

**User Story:** As a システム管理者, I want to JavaソースコードからAST解析でFactを自動抽出する, so that 属人化した知識の可視化の基盤を作れる

#### Acceptance Criteria

1. WHEN Javaソースコードディレクトリが指定される THEN the System SHALL パッケージ・クラス・インターフェース・列挙型の構造を解析し構造Factとして抽出する
2. WHEN Javaソースコードが解析される THEN the System SHALL メソッド呼び出し・コンストラクタ呼び出し・staticメソッド呼び出しの関係を呼び出しFactとして抽出する
3. WHEN Javaソースコードが解析される THEN the System SHALL クラスフィールド・メソッド引数・戻り値・JPAアノテーション付きEntityをデータFactとして抽出する
4. WHEN Javaソースコードが解析される THEN the System SHALL JDBC/JPA操作・REST Client呼び出し・ファイルI/O・JMS/Kafka操作を境界Factとして抽出する
5. WHEN Javaソースコードが解析される THEN the System SHALL @Transactional・synchronized・Bean Validationアノテーション・try-catch構造を制約Factとして抽出する
6. WHEN Factが抽出される THEN the System SHALL 各Factに一意の識別子・ファイルパス・行番号・クラス名・メソッド名を付与する
7. WHEN Javaソースコードが解析される THEN the System SHALL Springアノテーション（@Service, @Repository, @Controller, @Component）を認識しコンポーネント種別を識別する

### Requirement 2: Fact分類の自動化

**User Story:** As a システム管理者, I want to 抽出されたFactを自動的に分類する, so that グルーピングの前工程として整理された状態を得られる

#### Acceptance Criteria

1. WHEN Factが抽出される THEN the System SHALL ルールベースで構造・呼び出し・データ・境界・制約の5分類に自動分類する
2. WHEN 分類ルールが適用される THEN the System SHALL 分類結果に確信度スコアを付与する
3. WHEN 分類が完了する THEN the System SHALL 分類結果をJSON形式で出力する
4. WHEN 同一のソースコードに対して分類が実行される THEN the System SHALL 再現可能な同一の分類結果を生成する

### Requirement 3: Factグルーピング

**User Story:** As a 後任エンジニア, I want to Factが「人が理解できる単位」でグループ化される, so that 技術単位ではなく責務・振る舞い単位で理解できる

#### Acceptance Criteria

1. WHEN Fact分類が完了する THEN the System SHALL 責務・振る舞い・影響範囲を軸にFactをグループ化する
2. WHEN グルーピングが実行される THEN the System SHALL 技術単位（クラス・パッケージ）ではなく機能単位でグループを形成する
3. WHEN グループが形成される THEN the System SHALL 各グループに責務を示す名称を付与する
4. WHEN グループが形成される THEN the System SHALL グループ間の依存関係を明示する

### Requirement 4: LLMによる意味づけ・要約

**User Story:** As a 後任エンジニア, I want to Factグループに対してLLMが意味づけと要約を行う, so that 「なぜそうなっているか」の手がかりを得られる

#### Acceptance Criteria

1. WHEN Factグループが形成される THEN the System SHALL LLMを使用してグループの責務を自然言語で要約する
2. WHEN Factグループが形成される THEN the System SHALL LLMを使用して「確認すべき質問」を生成する
3. WHEN 意味づけが行われる THEN the System SHALL Factの事実情報とLLMの解釈を明確に区別して表示する
4. WHEN 質問が生成される THEN the System SHALL 質問の優先度を付与する

### Requirement 5: IR（中間表現）生成

**User Story:** As a システム管理者, I want to Factと意味づけを統合したIRを生成する, so that RAGナレッジとして活用できる

#### Acceptance Criteria

1. WHEN 意味づけが完了する THEN the System SHALL 責務・振る舞い・構成要素・境界・制約・意図・リスクを含むIRを生成する
2. WHEN IRが生成される THEN the System SHALL 人が読める形式と機械が扱える形式の両方で出力する
3. WHEN IRが生成される THEN the System SHALL RAGシステムに投入可能なベクトル化対応形式で出力する
4. WHEN IRが生成される THEN the System SHALL IRをJSON形式でシリアライズする
5. WHEN IRがシリアライズされる THEN the System SHALL シリアライズとデシリアライズで情報の欠損が発生しない

### Requirement 6: QA登録機構

**User Story:** As a 現任エンジニア, I want to AIが生成した質問に回答して知識を蓄積する, so that 属人知を構造化して保存できる

#### Acceptance Criteria

1. WHEN LLMが質問を生成する THEN the System SHALL 質問をユーザーに提示し回答入力を受け付ける
2. WHEN ユーザーが回答を入力する THEN the System SHALL 回答を対応するIRに紐づけて保存する
3. WHEN 質問が提示される THEN the System SHALL 自由入力とテンプレート質問の両方を提供する
4. WHEN 回答が蓄積される THEN the System SHALL 回答履歴を時系列で参照可能にする
5. WHEN 回答が登録される THEN the System SHALL 回答者情報と登録日時を記録する

### Requirement 7: RAG対話インターフェース

**User Story:** As a 後任エンジニア, I want to IRとQA回答をナレッジとしてRAG対話で質問する, so that 引き継ぎ資料を読まなくても対話で理解できる

#### Acceptance Criteria

1. WHEN ユーザーが質問を入力する THEN the System SHALL IRとQA回答から関連情報を検索して回答を生成する
2. WHEN 回答が生成される THEN the System SHALL 回答の根拠となったIR・QA回答への参照を表示する
3. WHEN 回答が生成される THEN the System SHALL Factに基づく事実と推測を区別して表示する
4. WHEN 検索結果が不十分な場合 THEN the System SHALL 追加のQA登録を促すメッセージを表示する

### Requirement 8: 将来の言語拡張を考慮した設計

**User Story:** As a システム管理者, I want to 将来的に他言語にも拡張可能な設計を持つ, so that Java以外のシステムにも適用できる

#### Acceptance Criteria

1. WHEN 解析エンジンが設計される THEN the System SHALL Java解析をプラグインとして実装し、将来の言語追加に備える
2. WHEN Factが抽出される THEN the System SHALL 言語に依存しない共通スキーマでFactを表現する
3. WHEN IRが生成される THEN the System SHALL Java固有の情報と言語共通の情報を分離して保持する
4. WHEN 新しい言語サポートが追加される THEN the System SHALL 既存のFact分類・グルーピング・IR生成ロジックを変更せずに動作する
