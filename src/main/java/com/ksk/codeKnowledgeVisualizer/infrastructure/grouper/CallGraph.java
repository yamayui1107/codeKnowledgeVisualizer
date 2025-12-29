package com.ksk.codeKnowledgeVisualizer.infrastructure.grouper;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * クラス間の呼び出し関係を表すシンプルな呼び出しグラフ。
 */
public class CallGraph {

    private final Map<String, Set<String>> edges = new HashMap<>();

    public void addEdge(String fromClass, String toClass) {
        if (fromClass == null || toClass == null || fromClass.isBlank() || toClass.isBlank()) {
            return;
        }
        edges.computeIfAbsent(fromClass, k -> new HashSet<>()).add(toClass);
        edges.computeIfAbsent(toClass, k -> new HashSet<>()); // ノードとして登録
    }

    public Set<String> getReachableClasses(String startClass) {
        if (startClass == null || startClass.isBlank()) {
            return Collections.emptySet();
        }
        Set<String> visited = new HashSet<>();
        dfs(startClass, visited);
        return visited;
    }

    private void dfs(String current, Set<String> visited) {
        if (!visited.add(current)) {
            return;
        }
        Set<String> next = edges.getOrDefault(current, Collections.emptySet());
        for (String n : next) {
            dfs(n, visited);
        }
    }

    public Map<String, Set<String>> getEdges() {
        return Collections.unmodifiableMap(edges);
    }
}



