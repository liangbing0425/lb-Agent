package com.lb.aiagent.ai.rag;

import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.rag.generation.augmentation.ContextualQueryAugmenter;

/**
 * 创建上下文查询增强器的工厂
 */
public class LoveAppContextualQueryAugmenterFactory {

    public static ContextualQueryAugmenter createInstance() {
        // 自定义提示词模板
        PromptTemplate promptTemplate = new PromptTemplate("""
                参考以下上下文信息回答用户问题。如果上下文中没有相关信息，请根据你的知识尽力回答，并告知用户这部分不在参考资料中。
                
                上下文信息：
                {context}
                
                用户问题：{query}
                
                请回答：
                """);

        return ContextualQueryAugmenter.builder()
                .promptTemplate(promptTemplate)
                .allowEmptyContext(true)
                .build();
    }
}
