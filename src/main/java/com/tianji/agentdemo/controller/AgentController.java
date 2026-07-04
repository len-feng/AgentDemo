package com.tianji.agentdemo.controller;

import com.tianji.agentdemo.service.RouterService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Agent 对话控制器。
 * 接收用户问题及会话 ID，通过 RouterService 路由到 LLM 处理并返回结果。
 */
@RestController
public class AgentController {

    private final RouterService routerService;

    public AgentController(RouterService routerService) {
        this.routerService = routerService;
    }

    /**
     * 对话接口。
     * POST /chat  body: {"sessionId": "xxx(可选)", "question": "..."}
     */
    @PostMapping("/chat")
    public String chat(@RequestBody ChatRequest request) {
        return routerService.route(request.getSessionId(), request.getQuestion());
    }

    /** 对话请求体 */
    public static class ChatRequest {
        /** 会话 ID，为空时使用默认会话 */
        private String sessionId;
        /** 用户问题 */
        private String question;

        public String getSessionId() {
            return sessionId;
        }

        public void setSessionId(String sessionId) {
            this.sessionId = sessionId;
        }

        public String getQuestion() {
            return question;
        }

        public void setQuestion(String question) {
            this.question = question;
        }
    }
}
