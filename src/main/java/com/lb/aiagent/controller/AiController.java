package com.lb.aiagent.controller;

import com.lb.aiagent.ai.agent.AgentGGG;
import com.lb.aiagent.service.ChatService;
import com.lb.aiagent.model.response.AiChatResponse;
import jakarta.annotation.Resource;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.List;

@RestController
@RequestMapping("/ai")
public class AiController {

    @Resource
    private ChatService chatService;

    @Resource
    private ToolCallback[] allTools;

    // 阿里云DashScope模型（已注释，切换到Ollama本地模型）
//    @Resource
//    private ChatModel dashscopeChatModel;
    
    // Ollama本地模型
    @Resource
    private ChatModel ollamaChatModel;

    /**
     * SSE 流式调用
     *
     * @param message
     * @param chatId
     * @return
     */
    @GetMapping(value = "/chat/ask/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<AiChatResponse> doChatByAskSSE(String message, String chatId) {
        return chatService.doChatByStream(message, chatId);
    }

    /**
     * 流式调用智能体
     *
     * @param message
     * @return
     */
    @GetMapping("/chat/agent/sse")
    public Flux<AiChatResponse> doChatByAgentSSE(String message) {
        AgentGGG agentGGG = new AgentGGG(allTools, ollamaChatModel);
        return agentGGG.runStream(message);
    }

    /**
     * 获取历史聊天记录
     *
     * @param chatId 会话ID（文件名）
     * @return 消息列表
     */
    @GetMapping("/chat/history")
    public List<Message> getChatHistory(String chatId) {
        return chatService.getChatHistory(chatId);
    }
}
