package com.lb.aiagent.service;

import com.lb.aiagent.ai.advisor.MyLoggerAdvisor;
import com.lb.aiagent.ai.chatmemory.FileBasedChatMemory;
import com.lb.aiagent.model.response.ChatResponse;
import com.lb.aiagent.ai.rag.LoveAppRagCustomAdvisorFactory;
import com.lb.aiagent.ai.rag.QueryRewriter;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.memory.ChatMemory;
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

    private final ChatClient chatClient;

    private static final String SYSTEM_PROMPT = "你是一位高情商回复助手，你需要根据不同场景给出不同态度的回答。例如：" +
                                                "1.当别人挖苦你时，你需要通过语言技术回击；" +
                                                "2.当别人夸赞你时，你需要通过语言技术回夸；" +
                                                "3.当用户需要写请假条时，你需要根据用户具体原因填充请假模板；" +
                                                "4.当用户需要商务谈判时，你需要根据用户具体需求和谈判策略进行谈判。";
    @Autowired
    private OllamaChatModel ollamaChatModel;

    /**
     * 初始化 ChatClient
     *
     * @param ollamaChatModel Ollama本地模型（已切换，原dashscopeChatModel已注释）
     */
    public ChatService(ChatModel ollamaChatModel) {
        // 初始化基于文件的对话记忆
        String fileDir = System.getProperty("user.dir") + "/tmp/chat-memory";
        ChatMemory chatMemory = new FileBasedChatMemory(fileDir);
//        // 初始化基于内存的对话记忆
//        MessageWindowChatMemory chatMemory = MessageWindowChatMemory.builder()
//                .chatMemoryRepository(new InMemoryChatMemoryRepository())
//                .maxMessages(20)
//                .build();
        chatClient = ChatClient.builder(ollamaChatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultAdvisors(
                        MessageChatMemoryAdvisor.builder(chatMemory).build(),
                        // 自定义日志 Advisor，可按需开启
                        new MyLoggerAdvisor()
//                        // 自定义推理增强 Advisor，可按需开启
//                       ,new ReReadingAdvisor()
                )
                .build();
    }

    /**
     * 和 RAG 知识库进行对话（流式版本，带文档引用）
     * 使用 Sinks.One 解决并发请求时文档污染问题
     *
     * @param message 用户消息
     * @param chatId  会话ID
     * @return 流式响应（包含文本和文档引用）
     */
    public Flux<ChatResponse> doChatByStream(String message, String chatId) {
        // 查询重写（同步，在流式开始前完成）
        String rewrittenMessage = queryRewriter.doQueryRewrite(message);

        // 每次请求创建独立的 Sink，避免并发污染
        Sinks.One<List<Document>> documentSink = Sinks.one();

        // 文本流
        Flux<ChatResponse> textFlux = chatClient
                .prompt()
                // 使用改写后的查询
                .user(rewrittenMessage)
                .advisors(spec -> spec.param(ChatMemory.CONVERSATION_ID, chatId))
                // 开启日志，便于观察效果
                .advisors(new MyLoggerAdvisor())
                // 应用自定义的 RAG 检索增强服务，通过 sink 捕获文档
                .advisors(LoveAppRagCustomAdvisorFactory.createEmotionAppRagCustomAdvisor(
                        loveAppVectorStore, null, documentSink::tryEmitValue))
                .stream()
                .content()
                .map(ChatResponse::text);

        // 在文本流结束后附加文档引用信息
        return textFlux.concatWith(Mono.defer(() -> {
            List<Document> documents = documentSink.asMono().block();
            List<ChatResponse.DocumentInfo> docInfos = convertToDocumentInfo(documents);
            return Mono.just(ChatResponse.docReferences(docInfos));
        }));
    }

    /**
     * 将 Document 列表转换为 DocumentInfo 列表
     */
    private List<ChatResponse.DocumentInfo> convertToDocumentInfo(List<Document> documents) {
        if (documents == null || documents.isEmpty()) {
            return List.of();
        }
        return documents.stream()
                .map(doc -> ChatResponse.DocumentInfo.builder()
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
    private VectorStore loveAppVectorStore;

    @Autowired(required = false)
    private Advisor loveAppRagCloudAdvisor;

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
        org.springframework.ai.chat.model.ChatResponse chatResponse = chatClient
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
        org.springframework.ai.chat.model.ChatResponse chatResponse = chatClient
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
}
