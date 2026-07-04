package com.tianji.agentdemo.memory;

import com.tianji.agentdemo.llm.Message;

import java.util.List;

/**
 * 对话记忆接口。
 * 用于在多轮对话间保持上下文，存储历史消息。
 */
public interface Memory {

    /** 添加一条消息 */
    void add(Message message);

    /** 获取所有历史消息 */
    List<Message> getMessages();

    /** 清空记忆 */
    void clear();
}
