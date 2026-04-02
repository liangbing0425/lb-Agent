package com.lb.aiagent.ai.rag;

import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.rag.Query;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.ai.document.Document;

import java.util.List;
import java.util.function.Consumer;

/**
 * 创建自定义的 RAG 检索增强顾问的工厂
 */
public class LoveAppRagCustomAdvisorFactory {

    /**
     * 创建自定义的 RAG 检索增强顾问（带文档捕获功能）
     *
     * @param vectorStore       向量存储
     * @param status            状态
     * @param documentSink      文档接收器，用于接收检索到的文档（解决并发问题）
     * @return 自定义的 RAG 检索增强顾问
     */
    public static Advisor createEmotionAppRagCustomAdvisor(VectorStore vectorStore, String status,
                                                           Consumer<List<Document>> documentSink) {
        // 过滤特定状态的文档
        Filter.Expression expression = null;
        if (StringUtils.isNotBlank(status)) {
            expression = new FilterExpressionBuilder()
                .eq("status", status)
                .build();
        }

        // 创建原始文档检索器
        DocumentRetriever originalRetriever = VectorStoreDocumentRetriever.builder()
                .vectorStore(vectorStore)
                .filterExpression(expression) // 过滤条件
                .similarityThreshold(0.5) // 相似度阈值
                .topK(3) // 返回文档数量
                .build();

        // 创建包装器，用于捕获检索到的文档
        DocumentRetriever capturingRetriever = new DocumentRetriever() {
            @Override
            public List<Document> retrieve(Query query) {
                List<Document> docs = originalRetriever.retrieve(query);
                // 通过 Consumer 回调传递文档，避免使用静态变量
                if (documentSink != null) {
                    documentSink.accept(docs);
                }
                return docs;
            }
        };
        
        return RetrievalAugmentationAdvisor.builder()
                .documentRetriever(capturingRetriever)
                .queryAugmenter(LoveAppContextualQueryAugmenterFactory.createInstance())
                .build();
    }

}
