package com.tianji.agentdemo.llm;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * LLM 请求参数封装。
 */
public class LlmRequest {

    /** 模型名称，不填则使用配置中的默认模型 */
    private String model;

    /** 对话消息列表 */
    private List<Message> messages = new ArrayList<>();

    /** 采样温度（0-2），越高输出越随机 */
    private double temperature = 0.7;

    /** 最大输出 token 数 */
    private int maxTokens = 2000;

    /** 工具定义列表，用于 function calling */
    private List<Map<String, Object>> tools;

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public List<Message> getMessages() {
        return messages;
    }

    public void setMessages(List<Message> messages) {
        this.messages = messages;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
    }

    public int getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(int maxTokens) {
        this.maxTokens = maxTokens;
    }

    public List<Map<String, Object>> getTools() {
        return tools;
    }

    public void setTools(List<Map<String, Object>> tools) {
        this.tools = tools;
    }
}
