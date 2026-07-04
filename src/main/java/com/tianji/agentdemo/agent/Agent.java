package com.tianji.agentdemo.agent;

/**
 * Agent 接口 —— 框架的核心抽象。
 * 每个 Agent 实现类代表一个具体的 AI 任务处理单元。
 */
public interface Agent {

    /**
     * 执行 Agent 任务。
     *
     * @param context 执行上下文，包含用户输入、消息历史、记忆等
     * @return 执行结果
     */
    AgentResult execute(AgentContext context);
}
