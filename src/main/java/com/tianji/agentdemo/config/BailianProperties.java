package com.tianji.agentdemo.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 百炼（Bailian）API 配置属性。
 * 在 application.properties 中以 bailian.* 前缀配置。
 */
@ConfigurationProperties(prefix = "bailian")
public class BailianProperties {

    /** 百炼 API Key，需在阿里云 DashScope 控制台获取 */
    private String apiKey = "";

    /** 百炼 API 基础地址 */
    private String baseUrl = "https://dashscope.aliyuncs.com";

    /** 默认模型，如 qwen-plus / qwen-max / qwen-turbo */
    private String defaultModel = "qwen-plus";

    /** HTTP 连接超时时间（秒） */
    private int connectTimeout = 30;

    /** HTTP 读取超时时间（秒） */
    private int readTimeout = 120;

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getDefaultModel() {
        return defaultModel;
    }

    public void setDefaultModel(String defaultModel) {
        this.defaultModel = defaultModel;
    }

    public int getConnectTimeout() {
        return connectTimeout;
    }

    public void setConnectTimeout(int connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    public int getReadTimeout() {
        return readTimeout;
    }

    public void setReadTimeout(int readTimeout) {
        this.readTimeout = readTimeout;
    }
}
