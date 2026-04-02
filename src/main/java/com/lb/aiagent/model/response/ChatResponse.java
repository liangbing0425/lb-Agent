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
public class ChatResponse {
    
    /**
     * 响应类型
     */
    public enum Type {
        /**
         * 文本内容
         */
        TEXT,
        /**
         * 文档引用（流结束时返回）
         */
        DOC_REFERENCES
    }
    
    /**
     * 响应类型
     */
    private Type type;
    
    /**
     * 文本内容（type=TEXT 时有效）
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
    public static ChatResponse text(String text) {
        return ChatResponse.builder()
                .type(Type.TEXT)
                .text(text)
                .build();
    }
    
    /**
     * 创建文档引用类型的响应
     */
    public static ChatResponse docReferences(List<DocumentInfo> documents) {
        return ChatResponse.builder()
                .type(Type.DOC_REFERENCES)
                .documents(documents)
                .build();
    }
}
