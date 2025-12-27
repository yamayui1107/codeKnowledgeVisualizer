# Code Knowledge Visualizer

Java ソースコードから静的解析で「事実（Fact）」を抽出し、Fact の分類・グルーピング・LLM による意味づけを行って **IR（中間表現）** を生成するツールです。  
設計書が存在しないレガシー Java システムの引き継ぎを楽にし、「何を聞けばいいか」を明確にすることを目的としています。

---

## 機能概要

- **Java 静的解析による Fact 抽出**
  - パッケージ / クラス / インターフェース / 列挙型
  - メソッド呼び出し / コンストラクタ呼び出し / static 呼び出し
  - フィールド / 引数 / 戻り値 / JPA エンティティ
  - JDBC / JPA / REST Client / ファイル I/O / MQ などの境界
  - `@Transactional` / `try-catch` などの制約
- **Fact 分類**
  - `FactType` を 5 つの `FactCategory`（STRUCTURE / INVOCATION / DATA / BOUNDARY / CONSTRAINT）にルールベースで分類
- **Fact グルーピング**
  - 呼び出しグラフに基づき、Controller などのエントリポイントを起点に「人が理解できる単位」の `FactGroup` を形成
  - グループ名付与・グループ間依存関係の設定
- **LLM による意味づけ・質問生成**
  - 各 `FactGroup` ごとに責務の要約（`Summary`）と「確認すべき質問（`Question`）」を生成
  - 現在は **Ollama** を LLM プロバイダとして利用
- **IR（Intermediate Representation）生成**
  - Fact ベース情報（構成要素 / 境界 / 制約 / 依存関係 / factIds）と LLM 生成情報（responsibility, behavior, intent, risks, questions）を統合した `IR` を生成
- **JSON ファイルによる永続化**
  - `JsonFileFactRepository` による Fact の保存
  - `JsonFileIRRepository` による IR の保存

---

## アーキテクチャ

- **クリーンアーキテクチャ風 4 レイヤ**
  - `domain`: `Fact`, `FactGroup`, `IR` などのドメインエンティティと `FactType` / `FactCategory` 等の値オブジェクト
  - `application`: `IRGenerator` や `LanguageParserPort` / `LLMServicePort` などのユースケース・ポート
  - `infrastructure`: JavaParser ベースの静的解析、ルールベース分類、グルーピング、Ollama 連携、JSON ストレージなどの具象実装
  - `presentation`: CLI エントリポイント `AnalyzerCLI`
- **主な外部ライブラリ**
  - Spring Boot 3.x
  - JavaParser
  - Jackson（`jackson-databind` + `jackson-datatype-jsr310`）
  - jqwik（Property-based Testing）
  - Lombok

詳細な設計は `.kiro/specs/code-knowledge-visualizer/design.md` を参照してください。

---

## 前提環境

- **Java**: 17
- **Maven**: 3.x
- **Ollama**（任意・推奨）
  - ローカルで `ollama serve` が起動していること
  - `llm.ollama.model` で指定したモデルが pull 済みであること

---

## セットアップ

```bash
git clone <this-repo>
cd codeKnowledgeVisualizer

# 依存関係の取得とビルド（テストも実行）
mvn clean test
```

テストがすべて通ることを確認してください（jqwik からの警告ログは仕様です）。

---

## 設定

`src/main/resources/application.properties` で LLM プロバイダと Ollama の設定を行います。

```properties
spring.application.name=codeKnowledgeVisualizer

# LLM configuration
llm.provider=ollama
llm.ollama.base-url=http://localhost:11434
llm.ollama.model=gemma3:12b
```

- **llm.provider**
  - 現状は `ollama` のみ実装済み（`OllamaAdapter`）。将来的に `openai` / `claude` などを追加予定。
- **llm.ollama.base-url**
  - Ollama サーバの URL（デフォルトは `http://localhost:11434` を想定）
- **llm.ollama.model**
  - 使用するモデル名（例: `llama3`, `gemma3:12b` など）

Fact / IR の保存先パスはプロパティで変更可能です（デフォルトはカレントディレクトリ直下）。

```properties
storage.fact.path=facts.json
storage.ir.path=irs.json
```

---

## 使い方（CLI）

本プロジェクトは Spring Boot の CLI アプリケーションとして動作します。  
エントリポイントは `presentation/cli/AnalyzerCLI` です。

### ビルド

```bash
mvn clean package -DskipTests
```

生成される JAR（例: `target/codeKnowledgeVisualizer-0.0.1-SNAPSHOT.jar`）を使用します。

### 解析の実行

```bash
java -jar target/codeKnowledgeVisualizer-0.0.1-SNAPSHOT.jar <sourceDir>
```

- `<sourceDir>`: 解析対象の **Java ソースコードディレクトリ** のパス
  - 例: `./example-project/src/main/java`

実行すると、内部で次のステップが走ります。

1. `LanguageParserPort`（`JavaParserAdapter`）による **Fact 抽出**
2. `RuleBasedFactClassifier` による **Fact 分類**
3. `CallGraphBasedGrouper` による **Fact グルーピング**
4. `LLMServicePort`（`OllamaAdapter`）による **要約・質問生成**
5. `IRGenerator` による **IR 生成** と `JsonFileIRRepository` への保存

標準出力には、以下のような進捗ログが出力されます。

```text
=== CodeKnowledgeVisualizer CLI ===
Source directory: /path/to/src
[1/5] Extracting Facts...
Extracted N facts
[2/5] Classifying Facts...
[3/5] Grouping Facts into FactGroups...
[4/5] Generating summaries and questions via LLM...
[5/5] Stored M IRs
Analysis pipeline finished.
```

---

## 出力ファイル

- **Fact JSON**
  - デフォルトパス: `facts.json`
  - 内容: `List<Fact>` を Jackson でシリアライズした JSON
- **IR JSON**
  - デフォルトパス: `irs.json`
  - 内容: `List<IR>` を Jackson でシリアライズした JSON

IR には、以下のような情報が含まれます（抜粋）。

- グループ基本情報: `id`, `groupId`, `name`, `version`, `createdAt` など
- LLM 意味情報: `responsibility`, `behavior`, `intent`, `risks`
- 構成情報: `components`, `boundaries`, `constraints`
- 依存関係: `dependencies`
- Fact との対応: `factIds`
- QA 情報: `questions`
- RAG 用テキスト: `embeddingText`

---

## テスト

テストは **Property-based Testing（jqwik）** を中心に構成されています。

```bash
mvn test
```

- `property` パッケージ配下に、要件をカバーするプロパティテストが定義されています。
  - Fact 抽出の完全性
  - 分類の網羅性と再現可能性
  - グルーピングの完全性
  - 質問生成の完全性
  - IR 完全性 / シリアライズ・デシリアライズのラウンドトリップ
  - 言語非依存スキーマ準拠 など
- `integration/AnalyzerCLITest` では、スタブ LLM とスタブ Parser を用いた **CLI の簡易 E2E テスト** を行っています。

---

## よくあるカスタマイズ

- **Ollama を使わずにテストだけしたい**
  - `llm.provider` を未設定、または別のスタブ実装に差し替えて実行します。
  - テストコードでは、`LLMServicePort` のスタブを利用しているため、Ollama なしでも `mvn test` は実行可能です。

- **Fact / IR の保存先を変更したい**
  - `application.properties` で `storage.fact.path`, `storage.ir.path` を任意のパスに変更してください。

---

## 今後の拡張予定

- 他言語（例: Kotlin, TypeScript）向けの `LanguageParserPort` 実装追加
- OpenAI / Claude など他 LLM プロバイダの `LLMServicePort` 実装
- QA 登録機構・RAG 対話インターフェース

設計の詳細や今後のステップは以下のドキュメントを参照してください。

- 要件: `.kiro/specs/code-knowledge-visualizer/requirements.md`
- 設計: `.kiro/specs/code-knowledge-visualizer/design.md`
- 実装タスクと進捗: `.kiro/specs/code-knowledge-visualizer/tasks.md`


