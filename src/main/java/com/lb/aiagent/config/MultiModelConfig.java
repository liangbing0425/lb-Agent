package com.lb.aiagent.config;

import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 多模型配置类
 * 支持多个Ollama模型实例和DashScope模型
 */
@Configuration
public class MultiModelConfig {

    @Value("${spring.ai.ollama.base-url}")
    private String ollamaBaseUrl;

    @Value("${spring.ai.dashscope.api-key}")
    private String dashscopeApiKey;

    /**
     * Qwen3 0.6B 模型
     */
    @Bean(name = "qwen3_06b_chatModel")
    public ChatModel qwen3_06b_chatModel() {
        return OllamaChatModel.builder()
                .ollamaApi(OllamaApi.builder()
                        .baseUrl(ollamaBaseUrl)
                        .build())
                .defaultOptions(OllamaOptions.builder()
                        .model("qwen3:0.6b")
                        .build())
                .build();
    }

    /**
     * Qwen3.5 0.8B 模型
     */
    @Bean(name = "qwen35_08b_chatModel")
    public ChatModel qwen35_08b_chatModel() {
        return OllamaChatModel.builder()
                .ollamaApi(OllamaApi.builder()
                        .baseUrl(ollamaBaseUrl)
                        .build())
                .defaultOptions(OllamaOptions.builder()
                        .model("qwen3.5:0.8b")
                        .build())
                .build();
    }

    /**
     * DashScope Qwen-Plus 模型（使用配置文件中的API Key）
     * 注意：需要先刷新 Maven 依赖，确保 spring-ai-starter-model-dashscope 已下载
     */
    @Bean(name = "dashscope_qwen_plus_chatModel")
    public ChatModel dashscope_qwen_plus_chatModel() {
        return DashScopeChatModel.builder()
                .dashScopeApi(DashScopeApi.builder()
                        .apiKey(dashscopeApiKey)
                        .build())
                .defaultOptions(DashScopeChatOptions.builder()
                        .withModel("qwen-plus")
                        .build())
                .build();
    }
}
