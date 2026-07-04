package com.tianji.agentdemo.tool;

import lombok.extern.slf4j.Slf4j;

import java.util.Map;

/**
 * 搜索工具（Mock 实现）。
 * 不调用真实搜索引擎，返回模拟的搜索结果数据。
 * 后续可替换为真实的搜索 API。
 */
@Slf4j
public class SearchTool implements Tool {

    @Override
    public String getName() {
        return "search";
    }

    @Override
    public String getDescription() {
        return "搜索互联网信息，返回相关结果摘要";
    }

    @Override
    public Map<String, Object> getParametersSchema() {
        return Map.of(
            "type", "object",
            "properties", Map.of(
                "query", Map.of(
                    "type", "string",
                    "description", "搜索关键词或问题"
                )
            ),
            "required", java.util.List.of("query")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> parameters) {
        String query = (String) parameters.get("query");
        log.info("[search] 执行搜索 | query={}", query);
        if (query == null || query.isBlank()) {
            log.warn("[search] 参数为空");
            return ToolResult.fail("query 参数不能为空");
        }
        ToolResult result = ToolResult.ok(mockSearch(query));
        log.info("[search] 搜索完成（Mock） | query={}", query);
        return result;
    }

    /** 生成模拟搜索结果 */
    private String mockSearch(String query) {
        return String.format(
            "搜索结果（Mock）:\n" +
            "1. [相关度 0.95] %s - 官方文档\n" +
            "2. [相关度 0.82] %s 教程与示例\n" +
            "3. [相关度 0.71] 关于 '%s' 的技术博客",
            query, query, query
        );
    }
}
