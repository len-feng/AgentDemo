package com.tianji.agentdemo.session;

import com.tianji.agentdemo.memory.SummarizingMemory;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 会话 —— 一个独立的对话窗口。
 * 每个会话拥有独立的 ID、名称和记忆实例，不同会话之间完全隔离。
 */
public class Session {

    /** 会话唯一标识 */
    private final String id;

    /** 会话名称（用户可自定义） */
    private final String name;

    /** 创建时间 */
    private final LocalDateTime createdAt;

    /** 该会话专属的对话记忆（带摘要功能） */
    private final SummarizingMemory memory;

    public Session(String name, SummarizingMemory memory) {
        this.id = UUID.randomUUID().toString().substring(0, 8);
        this.name = name;
        this.memory = memory;
        this.createdAt = LocalDateTime.now();
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public SummarizingMemory getMemory() {
        return memory;
    }
}
