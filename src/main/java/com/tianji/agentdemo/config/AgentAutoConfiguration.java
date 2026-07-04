package com.tianji.agentdemo.config;

import com.tianji.agentdemo.llm.LlmClient;
import com.tianji.agentdemo.llm.bailian.BailianLlmClient;
import com.tianji.agentdemo.tool.CalculatorTool;
import com.tianji.agentdemo.tool.SearchTool;
import com.tianji.agentdemo.tool.ToolRegistry;
import com.tianji.agentdemo.tool.WeatherTool;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Agent 框架自动装配配置。
 * 注册 LLM 客户端、工具注册中心及所有内置工具。
 */
@Configuration
@EnableConfigurationProperties(BailianProperties.class)
public class AgentAutoConfiguration {

    /** 百炼 LLM 客户端 Bean */
    @Bean
    public LlmClient llmClient(BailianProperties properties) {
        return new BailianLlmClient(properties);
    }

    /** 工具注册中心，预注册 calculator / search / weather 三个工具 */
    @Bean
    public ToolRegistry toolRegistry() {
        ToolRegistry registry = new ToolRegistry();
        registry.register(new CalculatorTool());
        registry.register(new SearchTool());
        registry.register(new WeatherTool());
        return registry;
    }
}
