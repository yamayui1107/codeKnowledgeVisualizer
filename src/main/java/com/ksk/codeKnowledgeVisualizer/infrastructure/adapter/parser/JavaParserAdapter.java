package com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.parser;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseProblemException;
import com.ksk.codeKnowledgeVisualizer.application.port.output.LanguageParserPort;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.parser.extractor.StructureFactExtractor;
import com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.parser.extractor.InvocationFactExtractor;
import com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.parser.extractor.DataFactExtractor;
import com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.parser.extractor.BoundaryFactExtractor;
import com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.parser.extractor.ConstraintFactExtractor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * JavaParser を用いて .java ファイルを解析するアダプター。
 * この段階では CompilationUnit までの解析基盤とファイル走査のみを提供し、
 * 実際の Fact 抽出は後続の Extractor に委譲する想定。
 */
@Component
public class JavaParserAdapter implements LanguageParserPort {

    private static final Logger log = LoggerFactory.getLogger(JavaParserAdapter.class);

    private final JavaParser javaParser = new JavaParser();
    private final StructureFactExtractor structureFactExtractor;
    private final InvocationFactExtractor invocationFactExtractor;
    private final DataFactExtractor dataFactExtractor;
    private final BoundaryFactExtractor boundaryFactExtractor;
    private final ConstraintFactExtractor constraintFactExtractor;

    public JavaParserAdapter(
            StructureFactExtractor structureFactExtractor,
            InvocationFactExtractor invocationFactExtractor,
            DataFactExtractor dataFactExtractor,
            BoundaryFactExtractor boundaryFactExtractor,
            ConstraintFactExtractor constraintFactExtractor) {
        this.structureFactExtractor = structureFactExtractor;
        this.invocationFactExtractor = invocationFactExtractor;
        this.dataFactExtractor = dataFactExtractor;
        this.boundaryFactExtractor = boundaryFactExtractor;
        this.constraintFactExtractor = constraintFactExtractor;
    }

    @Override
    public String getLanguageId() {
        return "java";
    }

    @Override
    public List<Fact> parse(Path sourcePath) {
        List<Fact> facts = new ArrayList<>();

        try (Stream<Path> paths = Files.walk(sourcePath)) {
            paths
                .filter(path -> path.toString().endsWith(".java"))
                .forEach(path -> parseFile(path, facts));
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to walk source directory: " + sourcePath, e);
        }

        return facts;
    }

    private void parseFile(Path file, List<Fact> facts) {
        try {
            String source = Files.readString(file);
            var parseResult = javaParser.parse(source);
            if (parseResult.isSuccessful() && parseResult.getResult().isPresent()) {
                var cu = parseResult.getResult().get();
                facts.addAll(structureFactExtractor.extract(cu, file));
                facts.addAll(invocationFactExtractor.extract(cu, file));
                facts.addAll(dataFactExtractor.extract(cu, file));
                facts.addAll(boundaryFactExtractor.extract(cu, file));
                facts.addAll(constraintFactExtractor.extract(cu, file));
                log.debug("Parsed Java file successfully: {}", file);
            } else {
                log.warn("Failed to parse Java file: {} problems={}", file, parseResult.getProblems());
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read Java file: " + file, e);
        } catch (ParseProblemException e) {
            log.warn("ParseProblemException while parsing file: {}", file, e);
        }
    }
}


