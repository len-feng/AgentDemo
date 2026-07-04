package com.tianji.agentdemo.controller;

import com.tianji.agentdemo.session.Session;
import com.tianji.agentdemo.session.SessionManager;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collection;

/**
 * 会话管理控制器。
 * 提供会话的创建、列表、删除功能，支持用户管理多个独立对话窗口。
 */
@RestController
public class SessionController {

    private final SessionManager sessionManager;

    public SessionController(SessionManager sessionManager) {
        this.sessionManager = sessionManager;
    }

    /**
     * 创建新会话。
     * POST /session/new  body: {"name": "新对话"}
     * 返回: {"id": "abc123", "name": "新对话"}
     */
    @PostMapping("/session/new")
    public SessionInfo create(@RequestBody NewSessionRequest request) {
        Session session = sessionManager.create(
            request.getName() != null ? request.getName() : "新对话"
        );
        return SessionInfo.from(session);
    }

    /**
     * 获取所有会话列表。
     * GET /session/list
     */
    @GetMapping("/session/list")
    public Collection<SessionInfo> list() {
        return sessionManager.list().stream()
            .map(SessionInfo::from)
            .toList();
    }

    /**
     * 删除指定会话（默认会话不可删除）。
     * DELETE /session/{id}
     */
    @DeleteMapping("/session/{id}")
    public String delete(@PathVariable String id) {
        boolean ok = sessionManager.delete(id);
        return ok ? "会话已删除" : "删除失败（默认会话不可删除，或会话不存在）";
    }

    /** 创建会话请求体 */
    public static class NewSessionRequest {
        private String name;
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }

    /** 会话信息响应体（不含内部 Memory 对象） */
    public static class SessionInfo {
        private String id;
        private String name;
        private String createdAt;

        static SessionInfo from(Session s) {
            SessionInfo info = new SessionInfo();
            info.id = s.getId();
            info.name = s.getName();
            info.createdAt = s.getCreatedAt().toString();
            return info;
        }

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getCreatedAt() { return createdAt; }
        public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    }
}
