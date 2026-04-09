package com.lb.aiagent.service;

import com.lb.aiagent.ai.advisor.MyLoggerAdvisor;
import com.lb.aiagent.ai.chatmemory.FileBasedChatMemory;
import com.lb.aiagent.model.request.AskChatRequest;
import com.lb.aiagent.model.response.AiChatResponse;
import com.lb.aiagent.ai.rag.RagCustomAdvisorFactory;
import com.lb.aiagent.ai.rag.QueryRewriter;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.document.Document;
import reactor.core.publisher.Mono;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.util.List;
import java.util.stream.Collectors;

@Component
@Slf4j
public class ChatService {

    private static final String SYSTEM_PROMPT = "你的名字叫Chat GGG，可以回答用户的问题（除非用户要求，你不应该输出表情符号）";
    
    @Autowired
    private OllamaChatModel ollamaChatModel;
    
    @Resource(name = "qwen3_06b_chatModel")
    private ChatModel qwen3_06b_model;
    
    @Resource(name = "qwen35_08b_chatModel")
    private ChatModel qwen35_08b_model;
    
    @Resource(name = "dashscope_qwen_plus_chatModel")
    private ChatModel dashscope_qwen_plus_model;

    /**
     * 和 RAG 知识库进行对话（流式版本，带文档引用）
     * 使用 Sinks.One 解决并发请求时文档污染问题
     *
     * @param request 请求对象，包含消息、会话ID、RAG配置和模型选择
     * @return 流式响应（包含文本和文档引用）
     */
    public Flux<AiChatResponse> doChatByStream(AskChatRequest request) {
        String message = request.getMessage();
        String chatId = request.getChatId();
        String modelName = request.getModel();
        AskChatRequest.RagConfig ragConfig = request.getRagConfig();
        
        // 根据模型名称选择对应的ChatModel
        ChatModel selectedModel = selectModel(modelName);
        
        // 动态创建 ChatClient
        String fileDir = System.getProperty("user.dir") + "/tmp/chat-memory";
        ChatMemory chatMemory = new FileBasedChatMemory(fileDir);
        ChatClient dynamicChatClient = ChatClient.builder(selectedModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultAdvisors(
                        MessageChatMemoryAdvisor.builder(chatMemory).build(),
                        new MyLoggerAdvisor()
                )
                .build();
        
        // 查询重写
        if (ragConfig.getEnableQueryRewrite() != null && ragConfig.getEnableQueryRewrite()) {
            message = queryRewriter.doQueryRewrite(message);
        }

        // 每次请求创建独立的 Sink，避免并发污染
        Sinks.One<List<Document>> documentSink = Sinks.one();

        // 文本流
        Flux<AiChatResponse> textFlux = dynamicChatClient
                .prompt()
                .user(message)
                .advisors(spec -> spec.param(ChatMemory.CONVERSATION_ID, chatId))
                // 开启日志，便于观察效果
                .advisors(new MyLoggerAdvisor())
                // 应用自定义的 RAG 检索增强服务，通过 sink 捕获文档
                // 传递 RAG 配置参数：topK, similarityThreshold, metadataFilter
                .advisors(RagCustomAdvisorFactory.createEmotionAppRagCustomAdvisor(
                        vectorStore,
                        documentSink::tryEmitValue,
                        ragConfig.getTopK(),
                        ragConfig.getSimilarityThreshold(),
                        ragConfig.getMetadataFilter()))
                .stream()
                .content()
                .map(AiChatResponse::text);

        // 在文本流结束后附加文档引用信息
        return textFlux.concatWith(Mono.defer(() -> {
            List<Document> documents = documentSink.asMono().block();
            List<AiChatResponse.DocumentInfo> docInfos = convertToDocumentInfo(documents);
            return Mono.just(AiChatResponse.docReferences(docInfos));
        }));
    }
    
    /**
     * 根据模型名称选择对应的ChatModel
     *
     * @param modelName 模型名称
     * @return 对应的ChatModel实例
     */
    private ChatModel selectModel(String modelName) {
        if (modelName == null || modelName.isEmpty()) {
            return qwen3_06b_model; // 默认使用配置的模型
        }
        
        return switch (modelName) {
            case "qwen3-0.6b" -> qwen3_06b_model;
            case "qwen3-5.8b", "qwen3.5-0.8b" -> qwen35_08b_model;
            case "qwen-plus" -> dashscope_qwen_plus_model;
            default -> qwen3_06b_model; // 默认模型
        };
    }

    /**
     * 将 Document 列表转换为 DocumentInfo 列表
     */
    private List<AiChatResponse.DocumentInfo> convertToDocumentInfo(List<Document> documents) {
        if (documents == null || documents.isEmpty()) {
            return List.of();
        }
        return documents.stream()
                .map(doc -> AiChatResponse.DocumentInfo.builder()
                        .id(doc.getId())
                        .content(doc.getText() != null ? 
                                doc.getText().substring(0, Math.min(100, doc.getText().length())) : "")
                        .build())
                .collect(Collectors.toList());
    }

    /**
     * JSON字符串转义
     */
    private String escapeJson(String str) {
        if (str == null) return "";
        return str.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    @Resource
    private VectorStore vectorStore;

    @Autowired(required = false)
    private Advisor ragCloudAdvisor;

    @Resource
    private VectorStore pgVectorVectorStore;

    @Resource
    private QueryRewriter queryRewriter;

    // AI 调用工具能力
    @Resource
    private ToolCallback[] allTools;

    /**
     * AI 恋爱报告功能（支持调用工具）
     *
     * @param message
     * @param chatId
     * @return
     */
    public String doChatWithTools(String message, String chatId) {
        // 初始化基于文件的对话记忆
        String fileDir = System.getProperty("user.dir") + "/tmp/chat-memory";
        ChatMemory chatMemory = new FileBasedChatMemory(fileDir);
        ChatClient dynamicChatClient = ChatClient.builder(ollamaChatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultAdvisors(
                        MessageChatMemoryAdvisor.builder(chatMemory).build(),
                        new MyLoggerAdvisor()
                )
                .build();
        
        org.springframework.ai.chat.model.ChatResponse chatResponse = dynamicChatClient
                .prompt()
                .user(message)
                .advisors(spec -> spec.param(ChatMemory.CONVERSATION_ID, chatId))
                // 开启日志，便于观察效果
                .advisors(new MyLoggerAdvisor())
                .toolCallbacks(allTools)
                .call()
                .chatResponse();
        String content = chatResponse.getResult().getOutput().getText();
        log.info("content: {}", content);
        return content;
    }

    // AI 调用 MCP 服务

    @Resource
    private ToolCallbackProvider toolCallbackProvider;

    /**
     * AI 恋爱报告功能（调用 MCP 服务）
     *
     * @param message
     * @param chatId
     * @return
     */
    public String doChatWithMcp(String message, String chatId) {
        // 初始化基于文件的对话记忆
        String fileDir = System.getProperty("user.dir") + "/tmp/chat-memory";
        ChatMemory chatMemory = new FileBasedChatMemory(fileDir);
        ChatClient dynamicChatClient = ChatClient.builder(ollamaChatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultAdvisors(
                        MessageChatMemoryAdvisor.builder(chatMemory).build(),
                        new MyLoggerAdvisor()
                )
                .build();
        
        org.springframework.ai.chat.model.ChatResponse chatResponse = dynamicChatClient
                .prompt()
                .user(message)
                .advisors(spec -> spec.param(ChatMemory.CONVERSATION_ID, chatId))
                // 开启日志，便于观察效果
                .advisors(new MyLoggerAdvisor())
                .toolCallbacks(toolCallbackProvider)
                .call()
                .chatResponse();
        String content = chatResponse.getResult().getOutput().getText();
        log.info("content: {}", content);
        return content;
    }

    /**
     * 获取指定会话的历史聊天记录
     *
     * @param chatId 会话ID（文件名）
     * @return 消息列表
     */
    public List<Message> getChatHistory(String chatId) {
        // 初始化基于文件的对话记忆
        String fileDir = System.getProperty("user.dir") + "/tmp/chat-memory";
        FileBasedChatMemory chatMemory = new FileBasedChatMemory(fileDir);
        return chatMemory.get(chatId);
    }
}
