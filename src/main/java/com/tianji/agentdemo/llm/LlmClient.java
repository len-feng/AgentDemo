package com.tianji.agentdemo.llm;

/**
 * LLM 客户端接口，抽象底层大模型调用。
 * 不同厂商（百炼、OpenAI 等）各自实现此接口。
 */
public interface LlmClient {

    /**
     * 发送对话请求并获取回复。
     *
     * @param request 请求参数（模型、消息、温度、工具定义等）
     * @return LLM 响应
     */
    LlmResponse chat(LlmRequest request);
}
