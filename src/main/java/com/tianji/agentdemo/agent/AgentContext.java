package com.tianji.agentdemo.agent;

import com.tianji.agentdemo.llm.Message;
import com.tianji.agentdemo.memory.Memory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Agent 执行上下文。
 * 贯穿单次 Agent 调用的完整生命周期，携带用户输入、对话消息、自定义属性和记忆。
 */
public class AgentContext {

    /** 当前用户输入 */
    private String userInput;

    /** 本次调用的消息列表（含 system / user / assistant 等） */
    private List<Message> messages = new ArrayList<>();

    /** 自定义属性，供不同 Agent 间传递数据 */
    private Map<String, Object> attributes = new HashMap<>();

    /** 对话记忆组件，用于跨轮次上下文保持 */
    private Memory memory;

    public String getUserInput() {
        return userInput;
    }

    public void setUserInput(String userInput) {
        this.userInput = userInput;
    }

    public List<Message> getMessages() {
        return messages;
    }

    public void setMessages(List<Message> messages) {
        this.messages = messages;
    }

    public Map<String, Object> getAttributes() {
        return attributes;
    }

    public void setAttributes(Map<String, Object> attributes) {
        this.attributes = attributes;
    }

    public Memory getMemory() {
        return memory;
    }

    public void setMemory(Memory memory) {
        this.memory = memory;
    }

    public void addAttribute(String key, Object value) {
        this.attributes.put(key, value);
    }

    public Object getAttribute(String key) {
        return this.attributes.get(key);
    }
}
