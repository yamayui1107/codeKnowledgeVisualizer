package com.ksk.codeKnowledgeVisualizer.presentation.cli;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.ksk.codeKnowledgeVisualizer.application.port.output.LLMServicePort;
import com.ksk.codeKnowledgeVisualizer.application.port.output.LanguageParserPort;
import com.ksk.codeKnowledgeVisualizer.application.usecase.IRDocumentExporter;
import com.ksk.codeKnowledgeVisualizer.application.usecase.IRGenerator;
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

    public AnalyzerCLI(
            LanguageParserPort languageParser,
            FactRepository factRepository,
            RuleBasedFactClassifier classifier,
            CallGraphBasedGrouper grouper,
            LLMServicePort llmService,
            IRGenerator irGenerator,
            IRRepository irRepository,
            IRDocumentExporter irDocumentExporter) {
        this.languageParser = languageParser;
        this.factRepository = factRepository;
        this.classifier = classifier;
        this.grouper = grouper;
        this.llmService = llmService;
        this.irGenerator = irGenerator;
        this.irRepository = irRepository;
        this.irDocumentExporter = irDocumentExporter;
    }

    @Override
    public void run(String... args) throws Exception {
        if (args.length < 1) {
            log.info("Usage:");
            log.info("  java -jar codeKnowledgeVisualizer.jar <sourceDir> [docsDir]");
            log.info("  java -jar codeKnowledgeVisualizer.jar export-docs [outputDir]");
            return;
        }

        if ("export-docs".equals(args[0])) {
            Path outputDir = args.length >= 2 ? Path.of(args[1]) : Path.of("docs");
            log.info("=== CodeKnowledgeVisualizer CLI (export-docs) ===");
            log.info("Output directory: {}", outputDir.toAbsolutePath());
            irDocumentExporter.exportAll(outputDir);
            log.info("IR document export finished.");
            return;
        }

        Path sourceDir = Path.of(args[0]);
        Path docsDir = args.length >= 2 ? Path.of(args[1]) : Path.of("docs");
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
}


