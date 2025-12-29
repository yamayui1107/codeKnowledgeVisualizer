package com.ksk.codeKnowledgeVisualizer.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.ksk.codeKnowledgeVisualizer.application.port.output.LLMServicePort;
import com.ksk.codeKnowledgeVisualizer.application.port.output.LanguageParserPort;
import com.ksk.codeKnowledgeVisualizer.application.usecase.CodeIndexExporter;
import com.ksk.codeKnowledgeVisualizer.application.usecase.CodeSnippetExporter;
import com.ksk.codeKnowledgeVisualizer.application.usecase.IRDocumentExporter;
import com.ksk.codeKnowledgeVisualizer.application.usecase.IRGenerator;
import com.ksk.codeKnowledgeVisualizer.application.usecase.KnowledgeBaseRegistrationService;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.FactGroup;
import com.ksk.codeKnowledgeVisualizer.domain.entity.IR;
import com.ksk.codeKnowledgeVisualizer.domain.repository.FactRepository;
import com.ksk.codeKnowledgeVisualizer.domain.repository.IRRepository;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactMetadata;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Question;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.QuestionCategory;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.QuestionPriority;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SpringComponentType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Summary;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.StructureFactData;
import com.ksk.codeKnowledgeVisualizer.infrastructure.classifier.RuleBasedFactClassifier;
import com.ksk.codeKnowledgeVisualizer.infrastructure.grouper.CallGraphBasedGrouper;
import com.ksk.codeKnowledgeVisualizer.presentation.cli.AnalyzerCLI;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * AnalyzerCLI を用いた簡易E2Eテスト。
 *
 * シンプルなスタブ実装を用いて、
 * Fact抽出 → 分類 → グルーピング → LLM意味づけ → IR生成
 * のパイプライン全体が実行されることを検証する。
 */
class AnalyzerCLITest {

    @TempDir
    Path tempDir;

    @Test
    void endToEndPipelineGeneratesIRsAndExportsMarkdown() throws Exception {
        Path srcDir = createSampleJavaProject(tempDir);

        InMemoryFactRepository factRepository = new InMemoryFactRepository();
        InMemoryIRRepository irRepository = new InMemoryIRRepository();
        LanguageParserPort languageParser = new StubLanguageParser();
        RuleBasedFactClassifier classifier = new RuleBasedFactClassifier();
        CallGraphBasedGrouper grouper = new CallGraphBasedGrouper();
        LLMServicePort llmService = new StubLlmService();
        IRGenerator irGenerator = new IRGenerator();
        Path docsDir = tempDir.resolve("docs");
        IRDocumentExporter exporter = new IRDocumentExporter(irRepository, factRepository, Optional.empty());
        KnowledgeBaseRegistrationService knowledgeBaseRegistrationService =
                new KnowledgeBaseRegistrationService(irRepository, new NoopKnowledgeBasePort());
        CodeIndexExporter codeIndexExporter =
                new CodeIndexExporter(factRepository, irRepository, new RuleBasedFactClassifier(), new CallGraphBasedGrouper());
        CodeSnippetExporter codeSnippetExporter = new CodeSnippetExporter(factRepository, irRepository, Optional.empty());

        AnalyzerCLI analyzerCLI = new AnalyzerCLI(
                languageParser,
                factRepository,
                classifier,
                grouper,
                llmService,
                irGenerator,
                irRepository,
                exporter,
                knowledgeBaseRegistrationService,
                codeIndexExporter,
                codeSnippetExporter,
                docsDir.toString());

        // CLI 実行（docs 出力先を明示指定）
        analyzerCLI.run(srcDir.toString(), docsDir.toString());

        // IR が生成されていること
        List<IR> all = irRepository.findAll();
        assertThat(all).isNotEmpty();

        // IR ドキュメントが出力されていること（docs/groups 配下）
        Path groupsDir = docsDir.resolve("groups");
        assertThat(Files.exists(groupsDir)).isTrue();
        try (var paths = Files.list(groupsDir)) {
            List<Path> files = paths.toList();
            assertThat(files).isNotEmpty();
            assertThat(files.get(0).getFileName().toString()).startsWith("group-");
        }
    }

    private Path createSampleJavaProject(Path baseDir) throws IOException {
        Path srcDir = baseDir.resolve("sample");
        Files.createDirectories(srcDir);

        String code = """
                package sample;

                public class SampleController {
                    public String hello(String name) {
                        return "Hello, " + name;
                    }
                }
                """;

        Files.writeString(srcDir.resolve("SampleController.java"), code);
        return srcDir;
    }

    /**
     * LanguageParserPort のシンプルなスタブ実装。
     * 実際のパースは行わず、固定の Structure Fact を1件返す。
     */
    static class StubLanguageParser implements LanguageParserPort {

        @Override
        public String getLanguageId() {
            return "java-stub";
        }

        @Override
        public List<Fact> parse(Path sourcePath) {
            String id = UUID.randomUUID().toString();
            SourceLocation location = SourceLocation.builder()
                    .filePath("sample/SampleController.java")
                    .className("SampleController")
                    .methodName(null)
                    .startLine(1)
                    .endLine(10)
                    .build();

            StructureFactData data = StructureFactData.builder()
                    .name("SampleController")
                    .packageName("sample")
                    .springComponentType(SpringComponentType.CONTROLLER)
                    .build();

            FactMetadata metadata = FactMetadata.builder()
                    .extractedAt(LocalDateTime.now())
                    .language("java")
                    .version("stub")
                    .build();

            Fact fact = Fact.builder()
                    .id(id)
                    .type(FactType.CLASS)
                    .sourceLocation(location)
                    .data(data)
                    .metadata(metadata)
                    .build();
            return List.of(fact);
        }
    }

    /**
     * メモリ上にのみ保存する簡易FactRepository。
     */
    static class InMemoryFactRepository implements FactRepository {

        private final List<Fact> store = new ArrayList<>();

        @Override
        public void save(Fact fact) {
            store.add(fact);
        }

        @Override
        public void saveAll(List<Fact> facts) {
            store.addAll(facts);
        }

        @Override
        public Optional<Fact> findById(String id) {
            return store.stream().filter(f -> f.getId().equals(id)).findFirst();
        }

        @Override
        public List<Fact> findBySourcePath(String sourcePath) {
            return store.stream()
                    .filter(f -> f.getSourceLocation() != null
                            && sourcePath.equals(f.getSourceLocation().getFilePath()))
                    .toList();
        }

        @Override
        public List<Fact> findAll() {
            return new ArrayList<>(store);
        }
    }

    /**
     * メモリ上にのみ保存する簡易IRRepository。
     */
    static class InMemoryIRRepository implements IRRepository {

        private final List<IR> store = new ArrayList<>();

        @Override
        public void save(IR ir) {
            store.add(ir);
        }

        @Override
        public Optional<IR> findById(String id) {
            return store.stream().filter(ir -> ir.getId().equals(id)).findFirst();
        }

        @Override
        public List<IR> findAll() {
            return new ArrayList<>(store);
        }
    }

    /**
     * LLMServicePort のスタブ実装。
     */
    static class StubLlmService implements LLMServicePort {

        @Override
        public Summary summarize(FactGroup group) {
            return Summary.builder()
                    .title("summary-" + group.getName())
                    .text("stub summary")
                    .build();
        }

        @Override
        public List<Question> generateQuestions(FactGroup group) {
            Question q = Question.builder()
                    .id(group.getId() + "-q1")
                    .text("stub question")
                    .priority(QuestionPriority.MEDIUM)
                    .category(QuestionCategory.INTENT)
                    .answered(false)
                    .build();
            return List.of(q);
        }

        @Override
        public String formatIrDocumentation(IR ir, String baseMarkdown) {
            // テスト用スタブ: ベース Markdown をそのまま返す
            return baseMarkdown;
        }

        @Override
        public String summarizeCodeSnippet(String snippetContext) {
            // テスト用スタブ: 固定のサマリを返す
            return "stub snippet summary";
        }
    }

    /**
     * KnowledgeBasePort の no-op 実装（integration テストでは外部連携を行わない）。
     */
    static class NoopKnowledgeBasePort implements com.ksk.codeKnowledgeVisualizer.application.port.output.KnowledgeBasePort {

        @Override
        public void registerDocument(com.ksk.codeKnowledgeVisualizer.domain.valueobject.KnowledgeDocument document) {
            // no-op
        }
    }
}


