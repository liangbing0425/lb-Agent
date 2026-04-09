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
public class RagCustomAdvisorFactory {

    /**
     * 创建自定义的 RAG 检索增强顾问
     *
     * @param vectorStore           向量存储
     * @param documentSink          文档接收器，用于接收检索到的文档（解决并发问题）
     * @param topK                  返回文档数量
     * @param similarityThreshold   相似度阈值（0-1）
     * @param filename              文件名过滤条件（可选），直接按 filename 字段过滤
     * @return 自定义的 RAG 检索增强顾问
     */
    public static Advisor createEmotionAppRagCustomAdvisor(VectorStore vectorStore,
                                                           Consumer<List<Document>> documentSink,
                                                           Integer topK,
                                                           Double similarityThreshold,
                                                           String filename) {
        // 构建过滤表达式
        Filter.Expression expression;
        if (StringUtils.isBlank(filename)) {
            expression = null;
        } else {
            expression = new FilterExpressionBuilder().eq("filename", filename.trim()).build();
        }

        // 使用配置的参数创建文档检索器
        DocumentRetriever originalRetriever = VectorStoreDocumentRetriever.builder()
                .vectorStore(vectorStore)
                .filterExpression(expression) // 过滤条件
                .similarityThreshold(similarityThreshold != null ? similarityThreshold : 0.5) // 相似度阈值
                .topK(topK != null ? topK : 3) // 返回文档数量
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
                .queryAugmenter(ContextualQueryAugmenterFactory.createInstance())
                .build();
    }

}
