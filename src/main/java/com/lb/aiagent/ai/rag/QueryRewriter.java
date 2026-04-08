package com.lb.aiagent.ai.rag;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;
import org.springframework.stereotype.Component;

@Component
public class QueryRewriter {

    private final QueryTransformer queryTransformer;

    public QueryRewriter(ChatModel ollamaChatModel) {
        // 1. 定义自定义的提示词模板
        // 【关键修改】必须包含 {target} 和 {query} 这两个占位符
        String customPrompt = """
                你是一个专业的搜索查询优化助手。
                你的任务是将用户的自然语言问题改写为更适合在 {target} 中检索的形式。
                请遵循以下规则：
                1. 去除无关的语气词和停用词。
                2. 提取核心实体和概念。
                3. 只输出改写后的查询，不要输出任何解释。
                
                用户问题: {query}
                改写后的查询:
                """;

        // 2. 创建 PromptTemplate 对象
        PromptTemplate promptTemplate = new PromptTemplate(customPrompt);

        // 3. 构建 ChatClient
        ChatClient.Builder builder = ChatClient.builder(ollamaChatModel);

        // 4. 构建 RewriteQueryTransformer，注入自定义模板
        this.queryTransformer = RewriteQueryTransformer.builder()
                .chatClientBuilder(builder)
                .promptTemplate(promptTemplate) // 注入自定义模板
                .targetSearchSystem("用户想要做什么") // 【关键修改】指定 {target} 的值
                .build();
    }

    public String doQueryRewrite(String prompt) {
        Query query = new Query(prompt);
        Query transformedQuery = queryTransformer.transform(query);
        return transformedQuery.text();
    }
}