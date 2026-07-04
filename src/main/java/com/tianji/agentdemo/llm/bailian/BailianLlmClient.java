package com.tianji.agentdemo.llm.bailian;

import tools.jackson.databind.ObjectMapper;
import com.tianji.agentdemo.config.BailianProperties;
import com.tianji.agentdemo.llm.LlmClient;
import com.tianji.agentdemo.llm.LlmRequest;
import com.tianji.agentdemo.llm.LlmResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 百炼 DashScope LLM 客户端实现。
 * 调用阿里云百炼平台兼容 OpenAI 格式的 Chat Completions API。
 * 支持 function calling（tool_calls）解析和思考过程（reasoning_content）提取。
 *
 * 请求体 message 序列化：
 * - 普通消息：{"role": "...", "content": "..."}
 * - 工具调用消息：{"role": "assistant", "tool_calls": [...]}
 * - 工具结果消息：{"role": "tool", "tool_call_id": "...", "content": "..."}
 */
@Slf4j
public class BailianLlmClient implements LlmClient {

    private final BailianProperties properties;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public BailianLlmClient(BailianProperties properties) {
        this.properties = properties;
        this.restTemplate = new RestTemplate();
        this.objectMapper = new ObjectMapper();
    }

    /**
     * 调用百炼 Chat Completions API。
     */
    @Override
    public LlmResponse chat(LlmRequest request) {
        long start = System.currentTimeMillis();
        try {
            String url = properties.getBaseUrl() + "/compatible-mode/v1/chat/completions";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(properties.getApiKey());

            // 构造请求体：messages 中可能包含 tool_calls 和 tool 消息
            Map<String, Object> body = new HashMap<>();
            body.put("model", request.getModel() != null ? request.getModel() : properties.getDefaultModel());
            body.put("messages", serializeMessages(request.getMessages()));
            body.put("temperature", request.getTemperature());
            body.put("max_tokens", request.getMaxTokens());
            if (request.getTools() != null && !request.getTools().isEmpty()) {
                body.put("tools", request.getTools());
            }

            log.info("[百炼] 发起请求 | model={} | messages={} | hasTools={}",
                body.get("model"), request.getMessages().size(), request.getTools() != null && !request.getTools().isEmpty());

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);

            long elapsed = System.currentTimeMillis() - start;
            log.info("[百炼] 收到响应 | 耗时={}ms | 状态码={}", elapsed, response.getStatusCode().value());

            return parseResponse(response.getBody());
        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - start;
            log.error("[百炼] 请求失败 | 耗时={}ms | error={}", elapsed, e.getMessage());
            LlmResponse errorResp = new LlmResponse();
            errorResp.setSuccess(false);
            errorResp.setErrorMessage(e.getMessage());
            return errorResp;
        }
    }

    /**
     * 将 Message 列表序列化为 API 所需的 JSON 格式。
     * 处理三种消息类型：普通消息、包含 tool_calls 的 assistant 消息、tool 结果消息。
     */
    private List<Map<String, Object>> serializeMessages(List<com.tianji.agentdemo.llm.Message> messages) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (com.tianji.agentdemo.llm.Message msg : messages) {
            Map<String, Object> m = new HashMap<>();
            m.put("role", msg.getRole());

            if (msg.getToolCalls() != null && !msg.getToolCalls().isEmpty()) {
                // assistant 消息携带 tool_calls
                m.put("tool_calls", msg.getToolCalls());
            } else if (msg.getToolCallId() != null) {
                // tool 角色消息，携带 tool_call_id
                m.put("tool_call_id", msg.getToolCallId());
                m.put("content", msg.getContent() != null ? msg.getContent() : "");
            } else {
                // 普通消息
                m.put("content", msg.getContent() != null ? msg.getContent() : "");
            }

            result.add(m);
        }
        return result;
    }

    /**
     * 解析百炼 API 返回的 JSON 响应。
     * 提取三种信息：
     * 1. reasoning_content —— 模型思考过程
     * 2. tool_calls —— 工具调用
     * 3. content —— 最终文本回复
     */
    @SuppressWarnings("unchecked")
    private LlmResponse parseResponse(String responseBody) throws Exception {
        Map<String, Object> root = objectMapper.readValue(responseBody, Map.class);

        LlmResponse resp = new LlmResponse();

        // 百炼 API 错误响应
        if (root.containsKey("code") && root.get("code") != null) {
            resp.setSuccess(false);
            resp.setErrorMessage(root.get("message") != null ? root.get("message").toString() : "API 调用失败");
            log.error("[百炼] API 返回错误 | code={} | message={}", root.get("code"), resp.getErrorMessage());
            return resp;
        }

        java.util.List<Map<String, Object>> choices = (java.util.List<Map<String, Object>>) root.get("choices");
        if (choices == null || choices.isEmpty()) {
            resp.setSuccess(false);
            resp.setErrorMessage("响应中没有 choices");
            log.error("[百炼] 响应为空");
            return resp;
        }

        Map<String, Object> choice = choices.get(0);
        Map<String, Object> message = (Map<String, Object>) choice.get("message");

        if (message == null) {
            resp.setSuccess(false);
            resp.setErrorMessage("响应中没有 message");
            return resp;
        }

        // 提取思考过程（qwen 系列模型支持 reasoning_content）
        Object reasoning = message.get("reasoning_content");
        if (reasoning != null && !reasoning.toString().isEmpty()) {
            resp.setReasoningContent(reasoning.toString());
            log.info("[百炼] 提取到思考过程 | length={}", resp.getReasoningContent().length());
        }

        // 提取 tool_calls（保留原始数据用于多步工具调用消息历史）
        java.util.List<Map<String, Object>> toolCalls = (java.util.List<Map<String, Object>>) message.get("tool_calls");
        if (toolCalls != null && !toolCalls.isEmpty()) {
            log.info("[百炼] 响应 → tool_calls | count={} | functions={}",
                toolCalls.size(), toolCalls.stream().map(tc -> {
                    Map<String, Object> fn = (Map<String, Object>) tc.get("function");
                    return fn != null ? fn.get("name") : "?";
                }).toList());

            resp.setRawToolCalls(toolCalls);

            // 同时将第一个 tool_call 序列化为 JSON 字符串，兼容现有 RouterService 解析逻辑
            Map<String, Object> toolCall = toolCalls.get(0);
            Map<String, Object> function = (Map<String, Object>) toolCall.get("function");
            Map<String, Object> toolCallPayload = new HashMap<>();
            toolCallPayload.put("type", "tool_call");
            toolCallPayload.put("name", function.get("name"));
            toolCallPayload.put("arguments", function.get("arguments"));
            resp.setContent(objectMapper.writeValueAsString(toolCallPayload));
        } else {
            // 直接文本回复
            Object content = message.get("content");
            resp.setContent(content != null ? content.toString() : "");
            log.debug("[百炼] 响应 → 直接回答 | length={}", resp.getContent().length());
        }

        // Token 用量统计
        Map<String, Object> usage = (Map<String, Object>) root.get("usage");
        if (usage != null && usage.get("total_tokens") != null) {
            resp.setTokensUsed(((Number) usage.get("total_tokens")).intValue());
            log.info("[百炼] Token 用量 | total={} | prompt={} | completion={}",
                usage.get("total_tokens"), usage.get("prompt_tokens"), usage.get("completion_tokens"));
        }

        resp.setSuccess(true);
        return resp;
    }
}
