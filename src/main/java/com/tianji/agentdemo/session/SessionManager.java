package com.tianji.agentdemo.session;

import com.tianji.agentdemo.llm.LlmClient;
import com.tianji.agentdemo.memory.SummarizingMemory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 会话管理器 —— 管理多个独立对话窗口。
 * 支持创建、获取、列出和删除会话，每个会话拥有独立的记忆实例。
 * 内置一个默认会话，无需显式创建即可使用。
 */
@Slf4j
@Component
public class SessionManager {

    /** 保留最近轮数，超出做摘要 */
    private static final int ROUNDS_TO_KEEP = 2;

    private final LlmClient llmClient;
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    /** 默认会话 ID */
    private final String defaultSessionId;

    public SessionManager(LlmClient llmClient) {
        this.llmClient = llmClient;
        // 创建默认会话，应用启动即可用
        Session defaultSession = new Session("默认对话", new SummarizingMemory(ROUNDS_TO_KEEP, llmClient));
        this.defaultSessionId = defaultSession.getId();
        sessions.put(defaultSession.getId(), defaultSession);
        log.info("[Session] 默认会话已创建 | id={}", defaultSessionId);
    }

    /** 创建新会话 */
    public Session create(String name) {
        Session session = new Session(name, new SummarizingMemory(ROUNDS_TO_KEEP, llmClient));
        sessions.put(session.getId(), session);
        log.info("[Session] 新会话已创建 | id={} | name={} | 当前会话总数={}", session.getId(), name, sessions.size());
        return session;
    }

    /** 根据 ID 获取会话，不存在时返回默认会话 */
    public Session get(String sessionId) {
        Session session = Optional.ofNullable(sessions.get(sessionId))
            .orElseGet(() -> {
                log.debug("[Session] 会话不存在，回退到默认会话 | requestedId={} | defaultId={}", sessionId, defaultSessionId);
                return sessions.get(defaultSessionId);
            });
        return session;
    }

    /** 删除会话（默认会话不可删除） */
    public boolean delete(String sessionId) {
        if (defaultSessionId.equals(sessionId)) {
            log.warn("[Session] 默认会话不可删除 | id={}", sessionId);
            return false;
        }
        Session removed = sessions.remove(sessionId);
        if (removed != null) {
            log.info("[Session] 会话已删除 | id={} | name={} | 剩余会话数={}", sessionId, removed.getName(), sessions.size());
            return true;
        }
        log.warn("[Session] 删除会话失败，会话不存在 | id={}", sessionId);
        return false;
    }

    /** 列出所有会话 */
    public Collection<Session> list() {
        return sessions.values();
    }

    /** 获取默认会话 ID */
    public String getDefaultSessionId() {
        return defaultSessionId;
    }
}
