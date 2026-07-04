package com.tianji.agentdemo.memory;

import com.tianji.agentdemo.llm.Message;

import java.util.ArrayList;
import java.util.List;

/**
 * 基于内存的简单对话记忆实现。
 * 当消息数量超过 maxMessages 时，自动淘汰最早的消息（FIFO）。
 */
public class SimpleMemory implements Memory {

    private final List<Message> messages = new ArrayList<>();

    /** 最多保留的消息条数 */
    private final int maxMessages;

    public SimpleMemory(int maxMessages) {
        this.maxMessages = maxMessages;
    }

    @Override
    public void add(Message message) {
        messages.add(message);
        // FIFO 淘汰策略：超出容量则移除最旧的消息
        while (messages.size() > maxMessages) {
            messages.remove(0);
        }
    }

    @Override
    public List<Message> getMessages() {
        // 返回副本，防止外部修改内部列表
        return new ArrayList<>(messages);
    }

    @Override
    public void clear() {
        messages.clear();
    }
}
