package com.lb.aiagent.model.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * RAG 对话响应 DTO
 * 用于封装流式响应中的文本内容和检索到的文档信息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiChatResponse {
    
    /**
     * 响应类型
     */
    public enum Type {
        /**
         * 文本内容
         */
        TEXT,
        /**
         * 工具调用
         */
        TOOL_CALL,
        /**
         * 推理
         */
        REASONING,
        /**
         * 文档引用
         */
        DOC_REFERENCES
    }
    
    /**
     * 响应类型
     */
    private Type type;
    
    /**
     * 文本内容
     */
    private String text;
    
    /**
     * 检索到的文档列表（type=DOC_REFERENCES 时有效）
     */
    private List<DocumentInfo> documents;
    
    /**
     * 文档简要信息
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DocumentInfo {
        /**
         * 文档ID
         */
        private String id;
        
        /**
         * 文档内容摘要（前100字符）
         */
        private String content;
        
        /**
         * 相似度得分
         */
        private Double score;
    }
    
    /**
     * 创建文本类型的响应
     */
    public static AiChatResponse text(String text) {
        return AiChatResponse.builder()
                .type(Type.TEXT)
                .text(text)
                .build();
    }

    /**
     * 创建推理类型的响应
     */
    public static AiChatResponse reasoning(String text) {
        return AiChatResponse.builder()
                .type(Type.REASONING)
                .text(text)
                .build();
    }

    /**
     * 创建工具调用类型的响应
     */
    public static AiChatResponse toolCall(String text) {
        return AiChatResponse.builder()
                .type(Type.TOOL_CALL)
                .text(text)
                .build();
    }
    
    /**
     * 创建文档引用类型的响应
     */
    public static AiChatResponse docReferences(List<DocumentInfo> documents) {
        return AiChatResponse.builder()
                .type(Type.DOC_REFERENCES)
                .documents(documents)
                .build();
    }
}
