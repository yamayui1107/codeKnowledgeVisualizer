package com.ksk.codeKnowledgeVisualizer.presentation.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

import com.ksk.codeKnowledgeVisualizer.application.port.output.LLMServicePort;
import com.ksk.codeKnowledgeVisualizer.application.port.output.LanguageParserPort;
import com.ksk.codeKnowledgeVisualizer.application.usecase.CodeIndexExporter;
import com.ksk.codeKnowledgeVisualizer.application.usecase.IRDocumentExporter;
import com.ksk.codeKnowledgeVisualizer.application.usecase.IRGenerator;
import com.ksk.codeKnowledgeVisualizer.application.usecase.KnowledgeBaseRegistrationService;
import com.ksk.codeKnowledgeVisualizer.application.usecase.CodeSnippetExporter;
import com.ksk.codeKnowledgeVisualizer.domain.entity.ClassifiedFact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.entity.FactGroup;
import com.ksk.codeKnowledgeVisualizer.domain.entity.IR;
import com.ksk.codeKnowledgeVisualizer.domain.repository.FactRepository;
import com.ksk.codeKnowledgeVisualizer.domain.repository.IRRepository;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Question;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.Summary;
import com.ksk.codeKnowledgeVisualizer.infrastructure.classifier.RuleBasedFactClassifier;
import com.ksk.codeKnowledgeVisualizer.infrastructure.grouper.CallGraphBasedGrouper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * CLI から解析パイプラインを実行するエントリポイント。
 *
 * 使用例:
 *   java -jar codeKnowledgeVisualizer.jar /path/to/src
 */
@Component
public class AnalyzerCLI implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AnalyzerCLI.class);

    private final LanguageParserPort languageParser;
    private final FactRepository factRepository;
    private final RuleBasedFactClassifier classifier;
    private final CallGraphBasedGrouper grouper;
    private final LLMServicePort llmService;
    private final IRGenerator irGenerator;
    private final IRRepository irRepository;
    private final IRDocumentExporter irDocumentExporter;
    private final KnowledgeBaseRegistrationService knowledgeBaseRegistrationService;
    private final CodeIndexExporter codeIndexExporter;
    private final CodeSnippetExporter codeSnippetExporter;
    private final Path docsRootDir;

    public AnalyzerCLI(
            LanguageParserPort languageParser,
            FactRepository factRepository,
            RuleBasedFactClassifier classifier,
            CallGraphBasedGrouper grouper,
            LLMServicePort llmService,
            IRGenerator irGenerator,
            IRRepository irRepository,
            IRDocumentExporter irDocumentExporter,
            KnowledgeBaseRegistrationService knowledgeBaseRegistrationService,
            CodeIndexExporter codeIndexExporter,
            CodeSnippetExporter codeSnippetExporter,
            @Value("${docs.root-dir:docs}") String docsRootDir) {
        this.languageParser = languageParser;
        this.factRepository = factRepository;
        this.classifier = classifier;
        this.grouper = grouper;
        this.llmService = llmService;
        this.irGenerator = irGenerator;
        this.irRepository = irRepository;
        this.irDocumentExporter = irDocumentExporter;
        this.knowledgeBaseRegistrationService = knowledgeBaseRegistrationService;
        this.codeIndexExporter = codeIndexExporter;
        this.codeSnippetExporter = codeSnippetExporter;
        this.docsRootDir = Path.of(docsRootDir);
    }

    @Override
    public void run(String... args) throws Exception {
        if (args.length < 1) {
            log.info("Usage:");
            log.info("  java -jar codeKnowledgeVisualizer.jar <sourceDir> [docsDir]");
            log.info("  java -jar codeKnowledgeVisualizer.jar export-docs [docsDir]");
            log.info("  java -jar codeKnowledgeVisualizer.jar push-to-dify [docsDir]");
            log.info("  java -jar codeKnowledgeVisualizer.jar export-index [docsDir]");
            log.info("  java -jar codeKnowledgeVisualizer.jar export-snippets [docsDir]");
            log.info("  java -jar codeKnowledgeVisualizer.jar clean [docsDir]");
            log.info("");
            log.info("No arguments given. Running default analysis for ./src/main/java -> ./docs ...");

            Path defaultSourceDir = Path.of("src/main/java");
            runAnalysis(defaultSourceDir, docsRootDir);
            return;
        }

        if ("export-docs".equals(args[0])) {
            Path outputDir = args.length >= 2 ? Path.of(args[1]) : docsRootDir;
            log.info("=== CodeKnowledgeVisualizer CLI (export-docs) ===");
            log.info("Output directory: {}", outputDir.toAbsolutePath());
            irDocumentExporter.exportAll(outputDir);
            log.info("IR document export finished.");
            return;
        }

        if ("push-to-dify".equals(args[0])) {
            Path docsDir = args.length >= 2 ? Path.of(args[1]) : docsRootDir;
            log.info("=== CodeKnowledgeVisualizer CLI (push-to-dify) ===");
            log.info("Docs directory: {}", docsDir.toAbsolutePath());
            knowledgeBaseRegistrationService.pushIrDocsToKnowledgeBase(docsDir);
            log.info("Push to Dify knowledge base finished.");
            return;
        }

        if ("export-index".equals(args[0])) {
            Path docsDir = args.length >= 2 ? Path.of(args[1]) : docsRootDir;
            log.info("=== CodeKnowledgeVisualizer CLI (export-index) ===");
            log.info("Docs directory: {}", docsDir.toAbsolutePath());
            codeIndexExporter.exportIndex(docsDir);
            log.info("Code index export finished.");
            return;
        }

        if ("export-snippets".equals(args[0])) {
            Path docsDir = args.length >= 2 ? Path.of(args[1]) : docsRootDir;
            log.info("=== CodeKnowledgeVisualizer CLI (export-snippets) ===");
            log.info("Docs directory: {}", docsDir.toAbsolutePath());
            codeSnippetExporter.exportSnippets(docsDir);
            log.info("Code snippets export finished.");
            return;
        }

        if ("clean".equals(args[0])) {
            Path docsDir = args.length >= 2 ? Path.of(args[1]) : docsRootDir;
            log.info("=== CodeKnowledgeVisualizer CLI (clean) ===");
            log.info("Docs directory: {}", docsDir.toAbsolutePath());
            cleanArtifacts(docsDir);
            log.info("Clean finished.");
            return;
        }

        Path sourceDir = Path.of(args[0]);
        Path docsDir = args.length >= 2 ? Path.of(args[1]) : docsRootDir;
        runAnalysis(sourceDir, docsDir);
    }

    private void runAnalysis(Path sourceDir, Path docsDir) throws Exception {
        if (!Files.exists(sourceDir)) {
            log.error("Source directory does not exist: {}", sourceDir);
            return;
        }

        log.info("=== CodeKnowledgeVisualizer CLI ===");
        log.info("Source directory: {}", sourceDir.toAbsolutePath());

        // 1. Fact抽出
        log.info("[1/5] Extracting Facts...");
        List<Fact> facts = languageParser.parse(sourceDir);
        factRepository.saveAll(facts);
        log.info("Extracted {} facts", facts.size());

        // 2. Fact分類
        log.info("[2/5] Classifying Facts...");
        List<ClassifiedFact> classified = classifier.classify(facts);
        log.info("Classified {} facts", classified.size());

        // 3. グルーピング
        log.info("[3/5] Grouping Facts into FactGroups...");
        List<FactGroup> groups = grouper.group(classified);
        log.info("Created {} fact groups", groups.size());

        // 4. LLM意味づけ＋5. IR生成
        log.info("[4/5] Generating summaries and questions via LLM...");
        for (FactGroup group : groups) {
            Summary summary = llmService.summarize(group);
            List<Question> questions = llmService.generateQuestions(group);

            IR ir = irGenerator.generate(
                    group,
                    summary,
                    /* behavior */ null,
                    /* intent */ null,
                    /* risks */ List.of(),
                    questions
            );
            irRepository.save(ir);
        }
        log.info("[5/5] Stored {} IRs", groups.size());
        log.info("Analysis pipeline finished.");

        // 6. IRドキュメントの自動生成
        log.info("Exporting IR documents to: {}", docsDir.toAbsolutePath());
        irDocumentExporter.exportAll(docsDir);
        log.info("IR document export finished.");
    }

    /**
     * 生成物（facts/irs JSON と docs 配下の Markdown）を削除する簡易クリーン処理。
     *
     * - JSON: <docs.root-dir>/data/**
     * - Markdown: <docs.root-dir>/groups/**, <docs.root-dir>/index/**, <docs.root-dir>/snippets/**
     */
    private void cleanArtifacts(Path docsDir) {
        // JSON（docs/data 配下）を削除
        deleteDirectoryRecursively(docsDir.resolve("data"));

        // Markdown（docs/groups, docs/index, docs/snippets 配下）を削除
        deleteDirectoryRecursively(docsDir.resolve("groups"));
        deleteDirectoryRecursively(docsDir.resolve("index"));
        deleteDirectoryRecursively(docsDir.resolve("snippets"));
    }

    private void deleteDirectoryRecursively(Path dir) {
        if (!Files.exists(dir)) {
            return;
        }
        try (var walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder())
                    .forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                            log.info("Deleted: {}", p.toAbsolutePath());
                        } catch (IOException e) {
                            log.warn("Failed to delete {}", p.toAbsolutePath(), e);
                        }
                    });
        } catch (IOException e) {
            log.warn("Failed to delete directory {}", dir.toAbsolutePath(), e);
        }
    }
}


