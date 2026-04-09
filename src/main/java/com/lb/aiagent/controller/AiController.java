package com.lb.aiagent.controller;

import com.lb.aiagent.ai.agent.AgentGGG;
import com.lb.aiagent.model.request.AskChatRequest;
import com.lb.aiagent.service.ChatService;
import com.lb.aiagent.model.response.AiChatResponse;
import jakarta.annotation.Resource;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;

@RestController
@RequestMapping("/ai")
public class AiController {

    @Resource
    private ChatService chatService;

    @Resource
    private ToolCallback[] allTools;
    
    // Ollama本地模型（多个）
    @Resource
    private OllamaChatModel ollamaChatModel;
    
    // 注入多个Ollama模型实例（通过不同的Bean名称）
    @Resource(name = "qwen3_06b_chatModel")
    private ChatModel qwen3_06b_model;
    
    @Resource(name = "qwen35_08b_chatModel")
    private ChatModel qwen35_08b_model;

    @Resource(name = "dashscope_qwen_plus_chatModel")
    private ChatModel dashscope_qwen_plus_model;

    /**
     * SSE 流式调用（Ask模式）
     *
     * @param request 请求参数，包含消息、对话ID、RAG配置和模型选择
     * @return 流式响应
     */
    @PostMapping(value = "/chat/ask/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<AiChatResponse> doChatByAskSSE(@RequestBody AskChatRequest request) {
        return chatService.doChatByStream(request);
    }

    /**
     * 流式调用智能体
     *
     * @param message 用户消息
     * @param model 模型名称（可选）：qwen3-0.6b, qwen3-5.8b, qwen-plus
     * @return 流式响应
     */
    @GetMapping("/chat/agent/sse")
    public Flux<AiChatResponse> doChatByAgentSSE(String message, @RequestParam(required = false) String model) {
        // 根据模型名称选择对应的ChatModel
        ChatModel selectedModel = selectModel(model);
        AgentGGG agentGGG = new AgentGGG(allTools, selectedModel);
        return agentGGG.runStream(message);
    }
    
    /**
     * 根据模型名称选择对应的ChatModel
     *
     * @param modelName 模型名称
     * @return 对应的ChatModel实例
     */
    private ChatModel selectModel(String modelName) {
        if (modelName == null || modelName.isEmpty()) {
            return ollamaChatModel; // 默认使用配置的模型
        }
        
        return switch (modelName) {
            case "qwen3-0.6b" -> qwen3_06b_model;
            case "qwen3-5.8b", "qwen3.5-0.8b" -> qwen35_08b_model;
            case "qwen-plus" -> dashscope_qwen_plus_model;
            default -> qwen3_06b_model; // 默认模型
        };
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
