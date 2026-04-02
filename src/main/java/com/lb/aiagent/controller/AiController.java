package com.lb.aiagent.controller;

import com.lb.aiagent.ai.agent.Manus;
import com.lb.aiagent.service.ChatService;
import com.lb.aiagent.model.response.ChatResponse;
import jakarta.annotation.Resource;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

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
    @GetMapping(value = "/love_app/chat/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ChatResponse> doChatWithLoveAppSSE(String message, String chatId) {
        return chatService.doChatByStream(message, chatId);
    }

    /**
     * 流式调用 Manus 超级智能体
     *
     * @param message
     * @return
     */
    @GetMapping("/manus/chat")
    public SseEmitter doChatWithManus(String message) {
        Manus yuManus = new Manus(allTools, ollamaChatModel);
        return yuManus.runStream(message);
    }
}
