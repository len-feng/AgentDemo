package com.tianji.agentdemo.llm;

import java.util.List;
import java.util.Map;

/**
 * LLM 对话消息模型。
 * role: system / user / assistant / tool
 * content: 消息正文（tool_calls 存在时可为 null）
 * toolCalls: assistant 角色的工具调用列表（function calling 协议）
 * toolCallId: tool 角色消息对应的调用 ID
 */
public class Message {

    /** 消息角色：system, user, assistant, tool */
    private String role;

    /** 消息内容（当有 toolCalls 时可为空） */
    private String content;

    /** assistant 角色的工具调用列表（function calling 协议） */
    private List<Map<String, Object>> toolCalls;

    /** tool 角色消息对应的 tool_call_id */
    private String toolCallId;

    public Message() {
    }

    public Message(String role, String content) {
        this.role = role;
        this.content = content;
    }

    /** 创建工具调用消息（assistant 角色，带 tool_calls） */
    public static Message toolCallsMessage(List<Map<String, Object>> toolCalls) {
        Message msg = new Message();
        msg.role = "assistant";
        msg.toolCalls = toolCalls;
        return msg;
    }

    /** 创建工具执行结果消息（tool 角色） */
    public static Message toolResultMessage(String toolCallId, String content) {
        Message msg = new Message();
        msg.role = "tool";
        msg.toolCallId = toolCallId;
        msg.content = content;
        return msg;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public List<Map<String, Object>> getToolCalls() {
        return toolCalls;
    }

    public void setToolCalls(List<Map<String, Object>> toolCalls) {
        this.toolCalls = toolCalls;
    }

    public String getToolCallId() {
        return toolCallId;
    }

    public void setToolCallId(String toolCallId) {
        this.toolCallId = toolCallId;
    }
}
