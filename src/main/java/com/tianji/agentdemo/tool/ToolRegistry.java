package com.tianji.agentdemo.tool;

import lombok.extern.slf4j.Slf4j;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工具注册中心。
 * 使用 ConcurrentHashMap 保证线程安全，支持运行时动态注册/移除工具。
 */
@Slf4j
public class ToolRegistry {

    /** 工具名 → 工具实例映射 */
    private final Map<String, Tool> tools = new ConcurrentHashMap<>();

    /** 注册工具 */
    public void register(Tool tool) {
        tools.put(tool.getName(), tool);
        log.info("[ToolRegistry] 工具已注册 | name={} | desc={}", tool.getName(), tool.getDescription());
    }

    /** 移除工具 */
    public void unregister(String name) {
        Tool removed = tools.remove(name);
        if (removed != null) {
            log.info("[ToolRegistry] 工具已移除 | name={}", name);
        } else {
            log.warn("[ToolRegistry] 移除工具失败，工具不存在 | name={}", name);
        }
    }

    /** 按名称获取工具 */
    public Optional<Tool> get(String name) {
        Optional<Tool> result = Optional.ofNullable(tools.get(name));
        if (result.isEmpty()) {
            log.debug("[ToolRegistry] 工具未找到 | name={}", name);
        }
        return result;
    }

    /** 获取所有已注册的工具 */
    public Collection<Tool> getAll() {
        return tools.values();
    }
}
