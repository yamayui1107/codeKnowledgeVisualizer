package com.ksk.codeKnowledgeVisualizer.infrastructure.adapter.parser.extractor;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import com.github.javaparser.Range;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.ksk.codeKnowledgeVisualizer.domain.entity.Fact;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactMetadata;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.FactType;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.MethodReference;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.SourceLocation;
import com.ksk.codeKnowledgeVisualizer.domain.valueobject.factdata.InvocationFactData;

import org.springframework.stereotype.Component;

/**
 * 呼び出しFact（メソッド呼び出し / コンストラクタ呼び出し / static呼び出し）を抽出する。
 */
@Component
public class InvocationFactExtractor {

    public List<Fact> extract(CompilationUnit cu, Path filePath) {
        List<Fact> facts = new ArrayList<>();
        String filePathString = filePath.toString();

        // メソッド呼び出し
        cu.findAll(MethodCallExpr.class).forEach(call -> {
            InvocationFactData data = buildInvocationDataForMethodCall(call);
            facts.add(createFact(FactType.METHOD_CALL, data, filePathString, call));
        });

        // コンストラクタ呼び出し（ObjectCreationExpr）
        cu.findAll(ObjectCreationExpr.class).forEach(creation -> {
            InvocationFactData data = buildInvocationDataForConstructorCall(creation);
            facts.add(createFact(FactType.CONSTRUCTOR_CALL, data, filePathString, creation));
        });

        return facts;
    }

    private InvocationFactData buildInvocationDataForMethodCall(MethodCallExpr call) {
        Optional<MethodDeclaration> callerMethod = findEnclosingMethod(call);

        MethodReference caller = MethodReference.builder()
                .className(getEnclosingClassName(call))
                .methodName(callerMethod.map(MethodDeclaration::getNameAsString).orElse("<init>"))
                .build();

        MethodReference callee = MethodReference.builder()
                .className(resolveTargetClass(call))
                .methodName(call.getNameAsString())
                .build();

        return InvocationFactData.builder()
                .caller(caller)
                .callee(callee)
                .arguments(call.getArguments().stream()
                        .map(Expression::toString)
                        .collect(Collectors.toList()))
                .isStatic(isStaticCall(call))
                .build();
    }

    private InvocationFactData buildInvocationDataForConstructorCall(ObjectCreationExpr creation) {
        Optional<MethodDeclaration> callerMethod = findEnclosingMethod(creation);

        MethodReference caller = MethodReference.builder()
                .className(getEnclosingClassName(creation))
                .methodName(callerMethod.map(MethodDeclaration::getNameAsString).orElse("<init>"))
                .build();

        MethodReference callee = MethodReference.builder()
                .className(creation.getType().getNameAsString())
                .methodName("<init>")
                .build();

        return InvocationFactData.builder()
                .caller(caller)
                .callee(callee)
                .arguments(creation.getArguments().stream()
                        .map(Expression::toString)
                        .collect(Collectors.toList()))
                .isStatic(false)
                .build();
    }

    private String getEnclosingClassName(Node node) {
        return findEnclosingClass(node)
                .map(ClassOrInterfaceDeclaration::getNameAsString)
                .orElse("");
    }

    private String resolveTargetClass(MethodCallExpr call) {
        return call.getScope()
                .map(scope -> scope.toString())
                .orElse("");
    }

    private boolean isStaticCall(MethodCallExpr call) {
        // 厳密なシンボル解決は行わず、単純にクラス名風のスコープで判定
        return call.getScope()
                .map(scope -> Character.isUpperCase(scope.toString().charAt(0)))
                .orElse(false);
    }

    private Fact createFact(
            FactType type,
            InvocationFactData data,
            String filePath,
            Node node
    ) {
        SourceLocation location = buildSourceLocation(filePath, node);
        FactMetadata metadata = FactMetadata.builder()
                .extractedAt(LocalDateTime.now())
                .language("java")
                .version(System.getProperty("java.version"))
                .build();

        return Fact.builder()
                .id(UUID.randomUUID().toString())
                .type(type)
                .sourceLocation(location)
                .data(data)
                .metadata(metadata)
                .build();
    }

    private SourceLocation buildSourceLocation(String filePath, Node node) {
        Range range = node.getRange().orElse(null);
        int start = range != null ? range.begin.line : -1;
        int end = range != null ? range.end.line : -1;

        return SourceLocation.builder()
                .filePath(filePath)
                .startLine(start)
                .endLine(end)
                .className(getEnclosingClassName(node))
                .methodName(findEnclosingMethod(node)
                        .map(MethodDeclaration::getNameAsString)
                        .orElse("<init>"))
                .build();
    }

    private Optional<MethodDeclaration> findEnclosingMethod(Node node) {
        Node current = node;
        while (current != null) {
            if (current instanceof MethodDeclaration method) {
                return Optional.of(method);
            }
            current = current.getParentNode().orElse(null);
        }
        return Optional.empty();
    }

    private Optional<ClassOrInterfaceDeclaration> findEnclosingClass(Node node) {
        Node current = node;
        while (current != null) {
            if (current instanceof ClassOrInterfaceDeclaration cls) {
                return Optional.of(cls);
            }
            current = current.getParentNode().orElse(null);
        }
        return Optional.empty();
    }
}


