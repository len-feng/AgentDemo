package com.tianji.agentdemo.llm;

import java.util.List;
import java.util.Map;

/**
 * LLM 响应封装。
 * 支持三种返回形式：
 * 1. 直接回答：content 为纯文本
 * 2. 工具调用：content 为 tool_call JSON，rawToolCalls 保留原始 tool_calls
 * 3. 思考过程：reasoningContent 保存模型的推理内容（qwen 等模型支持）
 */
public class LlmResponse {

    /** 请求是否成功 */
    private boolean success;

    /** 回复内容（纯文本或 tool_call JSON） */
    private String content;

    /** 模型的思考/推理过程（qwen-plus 等模型的 reasoning_content） */
    private String reasoningContent;

    /** 原始 tool_calls 数据，用于构建多步工具调用的消息历史 */
    private List<Map<String, Object>> rawToolCalls;

    /** 失败时的错误信息 */
    private String errorMessage;

    /** 消耗的 token 总数 */
    private int tokensUsed;

    /** 是否为工具调用 */
    public boolean isToolCall() {
        return rawToolCalls != null && !rawToolCalls.isEmpty();
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getReasoningContent() {
        return reasoningContent;
    }

    public void setReasoningContent(String reasoningContent) {
        this.reasoningContent = reasoningContent;
    }

    public List<Map<String, Object>> getRawToolCalls() {
        return rawToolCalls;
    }

    public void setRawToolCalls(List<Map<String, Object>> rawToolCalls) {
        this.rawToolCalls = rawToolCalls;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public int getTokensUsed() {
        return tokensUsed;
    }

    public void setTokensUsed(int tokensUsed) {
        this.tokensUsed = tokensUsed;
    }
}
