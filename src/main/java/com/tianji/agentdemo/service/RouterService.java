package com.tianji.agentdemo.service;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.tianji.agentdemo.llm.LlmClient;
import com.tianji.agentdemo.llm.LlmRequest;
import com.tianji.agentdemo.llm.LlmResponse;
import com.tianji.agentdemo.llm.Message;
import com.tianji.agentdemo.memory.SummarizingMemory;
import com.tianji.agentdemo.session.Session;
import com.tianji.agentdemo.session.SessionManager;
import com.tianji.agentdemo.tool.Tool;
import com.tianji.agentdemo.tool.ToolRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 路由服务 —— Agent 框架的决策核心。
 *
 * 实现 ReAct 模式的多步工具调用反馈循环：
 * 1. 通过 SessionManager 获取会话和记忆
 * 2. 构建消息列表 = system prompt + 历史记忆 + 当前用户问题
 * 3. 循环（最多 5 步）：
 *    a. 发送消息 + 工具定义给 LLM
 *    b. 提取思考过程（reasoning_content）
 *    c. 若 LLM 返回 tool_calls → 执行工具 → 工具结果回传 LLM → 继续循环
 *    d. 若 LLM 返回纯文本 → 最终答案 → 退出循环
 * 4. 将本轮对话写入会话记忆
 * 5. 返回最终结果
 *
 * Context 组成（按顺序）：
 * ┌─ System prompt（工具列表）
 * ├─ 历史摘要（SummarizingMemory 产出）
 * ├─ 最近完整对话轮次
 * ├─ 当前用户问题
 * ├─ 思考过程（如有）
 * ├─ 工具调用 → 工具结果（如有，可多步）
 * └─ 最终回复
 *
 * 上下文管理策略：
 * - 短期（本轮）：保留完整的 user → thinking → tool_calls → tool_results → answer 链条
 * - 长期（跨轮）：SummarizingMemory 保留最近 2 轮完整对话 + 更早内容的 LLM 摘要
 */
@Slf4j
@Service
public class RouterService {

    /** 单次请求最多允许的工具调用步数，防止死循环 */
    private static final int MAX_TOOL_STEPS = 5;

    private final LlmClient llmClient;
    private final ToolRegistry toolRegistry;
    private final SessionManager sessionManager;
    private final ObjectMapper objectMapper;

    public RouterService(LlmClient llmClient, ToolRegistry toolRegistry, SessionManager sessionManager) {
        this.llmClient = llmClient;
        this.toolRegistry = toolRegistry;
        this.sessionManager = sessionManager;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * 处理用户问题，支持多步工具调用反馈循环。
     *
     * @param sessionId 会话 ID，为空时使用默认会话
     * @param userQuestion 用户输入的问题
     * @return 最终回复内容
     */
    public String route(String sessionId, String userQuestion) {
        log.info("[Router] === 收到问题 === | sessionId={} | question={}", sessionId, userQuestion);

        Session session = sessionManager.get(sessionId);
        SummarizingMemory memory = session.getMemory();

        // 构建消息列表：[system prompt] + [历史记忆] + [当前用户问题]
        List<Message> messages = new ArrayList<>();
        messages.add(new Message("system", buildSystemPrompt()));
        messages.addAll(memory.getMessages());
        messages.add(new Message("user", userQuestion));

        int totalTokens = 0;
        int stepCount = 0;
        StringBuilder thinkingTrace = new StringBuilder();

        // ReAct 循环：工具调用 → 结果回传 → LLM 再判断，直到得到最终答案
        while (stepCount < MAX_TOOL_STEPS) {
            stepCount++;

            LlmRequest request = new LlmRequest();
            request.setMessages(messages);
            request.setTools(buildToolDefinitions());
            log.info("[Router] 第 {} 步 LLM 调用 | 当前消息数={}", stepCount, messages.size());

            LlmResponse response = llmClient.chat(request);

            if (!response.isSuccess()) {
                log.error("[Router] LLM 调用失败 | step={} | error={}", stepCount, response.getErrorMessage());
                return "调用 LLM 失败: " + response.getErrorMessage();
            }

            totalTokens += response.getTokensUsed();

            // 记录思考过程
            if (response.getReasoningContent() != null && !response.getReasoningContent().isEmpty()) {
                thinkingTrace.append("[思考] ").append(response.getReasoningContent()).append("\n");
                log.info("[Router] 第 {} 步思考过程 | length={}", stepCount, response.getReasoningContent().length());
            }

            // 判断 LLM 响应类型：工具调用 还是 最终回答
            if (response.isToolCall()) {
                // --- 工具调用路径 ---
                log.info("[Router] 第 {} 步 → 工具调用", stepCount);

                // 将 assistant 的 tool_calls 消息加入上下文
                messages.add(Message.toolCallsMessage(response.getRawToolCalls()));

                // 执行每一个 tool_call，将 tool 结果消息加入上下文
                for (Map<String, Object> tc : response.getRawToolCalls()) {
                    String toolCallId = (String) tc.getOrDefault("id", "unknown");
                    @SuppressWarnings("unchecked")
                    Map<String, Object> function = (Map<String, Object>) tc.get("function");
                    String toolName = (String) function.get("name");
                    String argumentsStr = (String) function.get("arguments");

                    String toolResult = executeSingleTool(toolName, toolCallId, argumentsStr);
                    messages.add(Message.toolResultMessage(toolCallId, toolResult));
                    thinkingTrace.append("[工具: ").append(toolName).append("] ").append(toolResult).append("\n");
                }
                // tool 结果已回传到 messages，继续循环让 LLM 基于结果生成最终回答
            } else {
                // --- 最终回答路径 ---
                String finalAnswer = response.getContent();
                log.info("[Router] 第 {} 步 → 最终回答 | tokensTotal={}", stepCount, totalTokens);

                // 将本轮对话写入记忆（只保存用户问题 + 最终回复，不保存中间工具调用细节）
                memory.add(new Message("user", userQuestion));
                memory.add(new Message("assistant", finalAnswer));

                // 返回给用户的内容：思考过程（可选）+ 最终答案
                if (!thinkingTrace.isEmpty()) {
                    return thinkingTrace + "\n[回答] " + finalAnswer;
                }
                return finalAnswer;
            }
        }

        // 超过最大步数仍未得到最终答案
        log.warn("[Router] 超过最大工具调用步数({})，返回最后结果", MAX_TOOL_STEPS);
        memory.add(new Message("user", userQuestion));
        memory.add(new Message("assistant", "（工具调用未完成，超过最大步数限制）"));
        return thinkingTrace + "\n[提示] 工具调用步数超过上限，请尝试简化问题。";
    }

    /** 兼容旧接口 */
    public String route(String userQuestion) {
        return route(null, userQuestion);
    }

    /**
     * 执行单个工具调用。
     * 查找工具 → 解析参数 → 执行 → 返回结果文本。
     */
    @SuppressWarnings("unchecked")
    private String executeSingleTool(String toolName, String toolCallId, String argumentsStr) {
        long start = System.currentTimeMillis();

        var tool = toolRegistry.get(toolName);
        if (tool.isEmpty()) {
            log.warn("[Router] 未知工具 | tool={} | toolCallId={}", toolName, toolCallId);
            return "错误: 未知工具 " + toolName;
        }

        try {
            Map<String, Object> parameters = objectMapper.readValue(
                argumentsStr, new TypeReference<Map<String, Object>>() {});
            var result = tool.get().execute(parameters);
            long elapsed = System.currentTimeMillis() - start;

            if (result.isSuccess()) {
                log.info("[Router] 工具执行成功 | tool={} | 耗时={}ms | output={}",
                    toolName, elapsed, truncate(result.getOutput(), 100));
                return result.getOutput();
            } else {
                log.error("[Router] 工具执行失败 | tool={} | 耗时={}ms | error={}",
                    toolName, elapsed, result.getErrorMessage());
                return "工具执行失败: " + result.getErrorMessage();
            }
        } catch (Exception e) {
            log.error("[Router] 工具参数解析失败 | tool={} | args={} | error={}",
                toolName, argumentsStr, e.getMessage());
            return "工具参数解析失败: " + e.getMessage();
        }
    }

    private String truncate(String s, int maxLen) {
        return s.length() <= maxLen ? s : s.substring(0, maxLen) + "...";
    }

    /** 构建 system prompt */
    private String buildSystemPrompt() {
        StringBuilder sb = new StringBuilder();
        sb.append("你是一个智能助手。根据用户的问题，你可以选择直接回答，或者调用工具来获取信息。\n");
        sb.append("如果可以通过工具获取更准确的信息，请调用工具；否则直接回答。\n");
        sb.append("调用工具后，请基于工具返回的结果，用自然语言给用户一个完整的回答。\n");
        sb.append("可用工具:\n");
        for (Tool tool : toolRegistry.getAll()) {
            sb.append("- ").append(tool.getName()).append(": ").append(tool.getDescription()).append("\n");
        }
        return sb.toString();
    }

    /** 将 ToolRegistry 中的所有工具转为 OpenAI function calling 格式 */
    private List<Map<String, Object>> buildToolDefinitions() {
        List<Map<String, Object>> tools = new ArrayList<>();
        for (Tool tool : toolRegistry.getAll()) {
            Map<String, Object> def = new HashMap<>();
            def.put("type", "function");
            Map<String, Object> function = new HashMap<>();
            function.put("name", tool.getName());
            function.put("description", tool.getDescription());
            function.put("parameters", tool.getParametersSchema());
            def.put("function", function);
            tools.add(def);
        }
        return tools;
    }
}
