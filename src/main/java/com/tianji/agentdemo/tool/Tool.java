package com.tianji.agentdemo.tool;

import java.util.Map;

/**
 * 工具接口 —— Agent 可调用的外部能力抽象。
 * 每个工具需要提供名称、描述、参数 JSON Schema 以及执行逻辑。
 * 工具的 name / description / parametersSchema 会通过 function calling 提供给 LLM。
 */
public interface Tool {

    /** 工具名称（LLM function calling 的 function name） */
    String getName();

    /** 工具功能描述，帮助 LLM 判断何时调用 */
    String getDescription();

    /** 参数 JSON Schema，定义工具接受的参数结构 */
    Map<String, Object> getParametersSchema();

    /**
     * 执行工具逻辑。
     *
     * @param parameters LLM 传入的参数键值对
     * @return 工具执行结果
     */
    ToolResult execute(Map<String, Object> parameters);
}
