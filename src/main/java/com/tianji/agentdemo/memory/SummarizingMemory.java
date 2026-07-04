package com.tianji.agentdemo.memory;

import com.tianji.agentdemo.llm.LlmClient;
import com.tianji.agentdemo.llm.LlmRequest;
import com.tianji.agentdemo.llm.LlmResponse;
import com.tianji.agentdemo.llm.Message;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 带自动摘要的对话记忆实现。
 *
 * 策略：
 * - 保留最近 N 轮对话（每轮 = 1 user + 1 assistant，共 2 条消息）的完整内容
 * - 超出保留轮数的旧消息，通过 LLM 压缩为一段摘要
 * - 摘要以 system 消息形式置于消息列表最前面
 * - 后续再有消息超出窗口时，将旧摘要与新内容合并总结
 */
@Slf4j
public class SummarizingMemory implements Memory {

    /** 非 system 消息（user / assistant）的原始列表 */
    private final List<Message> conversationMessages = new ArrayList<>();

    /** 保留的最近轮数，默认 2 */
    private final int roundsToKeep;

    /** LLM 客户端，用于生成摘要 */
    private final LlmClient llmClient;

    /** 历史对话的累积摘要 */
    private String summary = "";

    /**
     * @param roundsToKeep 保留最近几轮完整对话，超出部分做摘要
     * @param llmClient    LLM 客户端
     */
    public SummarizingMemory(int roundsToKeep, LlmClient llmClient) {
        this.roundsToKeep = roundsToKeep;
        this.llmClient = llmClient;
    }

    @Override
    public void add(Message message) {
        // system 消息不参与轮次计数，直接忽略
        if ("system".equalsIgnoreCase(message.getRole())) {
            return;
        }

        conversationMessages.add(message);

        // 每满一轮（2 条消息）检查一次，超出保留轮数时触发摘要
        while (conversationMessages.size() > roundsToKeep * 2) {
            Message oldest1 = conversationMessages.remove(0);
            Message oldest2 = conversationMessages.remove(0);
            log.info("[Memory] 触发摘要压缩 | 当前消息数={} | 保留轮数={} | 摘要前长度={}",
                conversationMessages.size() + 2, roundsToKeep, summary.length());
            summary = summarizePair(oldest1, oldest2);
            log.info("[Memory] 摘要完成 | 新摘要长度={}", summary.length());
        }
    }

    @Override
    public List<Message> getMessages() {
        List<Message> result = new ArrayList<>();

        // 摘要作为 system 消息放在最前面
        if (summary != null && !summary.isEmpty()) {
            result.add(new Message("system", "以下是历史对话的摘要，请基于摘要和后续对话继续:\n" + summary));
        }

        // 最近 N 轮的完整消息
        result.addAll(conversationMessages);
        log.debug("[Memory] 获取消息 | 摘要长度={} | 最近消息数={}", summary.length(), conversationMessages.size());
        return result;
    }

    @Override
    public void clear() {
        log.info("[Memory] 清空记忆 | 清除消息数={} | 摘要长度={}", conversationMessages.size(), summary.length());
        conversationMessages.clear();
        summary = "";
    }

    /**
     * 将最早的一轮对话压缩为摘要。
     * 如果已有历史摘要，则将旧摘要与新内容合并做二次总结。
     */
    private String summarizePair(Message oldest1, Message oldest2) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("请将以下对话内容用一段简洁的文字总结（保留关键信息和结论），只返回总结文本，不要多余的话:\n");

        // 已有历史摘要时，先放入旧摘要
        if (summary != null && !summary.isEmpty()) {
            prompt.append("之前的对话摘要: ").append(summary).append("\n");
        }

        prompt.append("新对话:\n");
        prompt.append(oldest1.getRole()).append(": ").append(oldest1.getContent()).append("\n");
        prompt.append(oldest2.getRole()).append(": ").append(oldest2.getContent()).append("\n");

        LlmRequest request = new LlmRequest();
        request.setMessages(Collections.singletonList(new Message("user", prompt.toString())));
        request.setTemperature(0.3);
        request.setMaxTokens(500);

        LlmResponse response = llmClient.chat(request);
        if (response.isSuccess()) {
            log.debug("[Memory] 摘要 LLM 调用成功 | tokensUsed={}", response.getTokensUsed());
            return response.getContent();
        }
        // LLM 调用失败时，回退为简单拼接
        log.warn("[Memory] 摘要 LLM 调用失败，回退为拼接 | error={}", response.getErrorMessage());
        return summary + "\n[user]: " + oldest1.getContent() + "\n[assistant]: " + oldest2.getContent();
    }
}
