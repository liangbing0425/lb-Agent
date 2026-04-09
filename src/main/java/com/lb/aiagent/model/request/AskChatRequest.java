package com.lb.aiagent.model.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Ask 模式聊天请求 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AskChatRequest {
    
    /**
     * 用户消息
     */
    private String message;
    
    /**
     * 会话ID
     */
    private String chatId;
    
    /**
     * 模型名称（可选）
     * 支持: qwen3-0.6b, qwen3-5.8b, qwen-plus
     */
    private String model;
    
    /**
     * RAG配置
     */
    @Builder.Default
    private RagConfig ragConfig = new RagConfig();
    
    /**
     * RAG配置参数
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RagConfig {
        
        /**
         * 文档检索数量（默认3）
         */
        @Builder.Default
        private Integer topK = 3;
        
        /**
         * 检索匹配阈值（0-1之间，默认0.5）
         */
        @Builder.Default
        private Double similarityThreshold = 0.5;
        
        /**
         * 元数据关键词过滤（可选）
         */
        private String metadataFilter;
        
        /**
         * 是否启用查询重写（默认false）
         */
        @Builder.Default
        private Boolean enableQueryRewrite = false;
        
        /**
         * 是否启用多查询扩展（默认false）
         */
        @Builder.Default
        private Boolean enableMultiQuery = false;
    }
}
