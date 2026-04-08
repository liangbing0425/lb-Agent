package com.lb.aiagent.ai.agent;

import cn.hutool.core.util.StrUtil;
import com.lb.aiagent.model.constant.AgentState;
import com.lb.aiagent.model.response.AiChatResponse;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 抽象基础代理类，用于管理代理状态和执行流程。
 * <p>
 * 提供状态转换、内存管理和基于步骤的执行循环的基础功能。
 * 子类必须实现step方法。
 */
@Data
@Slf4j
public abstract class BaseAgent {

    // 核心属性
    private String name;

    // 提示词
    private String systemPrompt;
    private String nextStepPrompt;

    // 代理状态
    private AgentState state = AgentState.IDLE;

    // 执行步骤控制
    private int currentStep = 0;
    private int maxSteps = 10;

    // LLM 大模型
    private ChatClient chatClient;

    // Memory 记忆（需要自主维护会话上下文）
    private List<Message> messageList = new ArrayList<>();

    // Flux Sink（用于在 step 中推送流式数据）
    private transient Sinks.Many<AiChatResponse> fluxSink;

    /**
     * 运行代理（流式输出）
     *
     * @param userPrompt 用户提示词
     * @return Flux<AiChatResponse> 流式响应
     */
    public Flux<AiChatResponse> runStream(String userPrompt) {
        // 1、基础校验
        if (this.state != AgentState.IDLE) {
            return Flux.just(AiChatResponse.text("错误：无法从该状态运行代理：" + this.state));
        }
        if (StrUtil.isBlank(userPrompt)) {
            return Flux.just(AiChatResponse.text("错误：不能使用空提示词运行代理"));
        }

        // 2、创建 Sink 用于异步推送数据
        this.fluxSink = Sinks.many().unicast().onBackpressureBuffer();
        Sinks.Many<AiChatResponse> sink = this.fluxSink;

        // 3、使用线程异步处理，避免阻塞主线程
        CompletableFuture.runAsync(() -> {
            try {
                // 更改状态
                this.state = AgentState.RUNNING;
                // 记录消息上下文
                messageList.add(new UserMessage(userPrompt));

                // 执行循环
                for (int i = 0; i < maxSteps && state != AgentState.FINISHED; i++) {
                    int stepNumber = i + 1;
                    currentStep = stepNumber;
                    log.info("Executing step {}/{}", stepNumber, maxSteps);

                    // 单步执行
                    String stepResult = step();
                    String result;
                    if ("行动结束".equals(stepResult)) {
                        result = stepResult;
                    } else {
                        result = stepResult + "\n";
                    }

                    // 发送步骤结果到 Flux
                    sink.tryEmitNext(AiChatResponse.text(result));
                }

                // 检查是否超出步骤限制
                if (currentStep >= maxSteps) {
                    state = AgentState.FINISHED;
                    sink.tryEmitNext(AiChatResponse.text("执行结束：达到最大步骤（" + maxSteps + "）"));
                }

                // 正常完成
                sink.tryEmitComplete();
            } catch (Exception e) {
                state = AgentState.ERROR;
                log.error("error executing agent", e);
                sink.tryEmitNext(AiChatResponse.text("执行错误：" + e.getMessage()));
                sink.tryEmitComplete();
            } finally {
                // 清理资源
                this.cleanup();
            }
        });

        // 4、设置 Flux 的取消订阅回调
        Flux<AiChatResponse> flux = sink.asFlux();
        flux = flux.doOnCancel(() -> {
            this.state = AgentState.ERROR;
            this.cleanup();
            log.warn("Flux subscription cancelled");
        });

        return flux;
    }

    /**
     * 定义单个步骤
     *
     * @return
     */
    public abstract String step();

    /**
     * 清理资源
     */
    protected void cleanup() {
        // 子类可以重写此方法来清理资源
    }

    /**
     * 向 Flux 推送数据（供子类使用）
     *
     * @param response AiChatResponse 响应对象
     */
    protected void emitToFlux(AiChatResponse response) {
        if (fluxSink != null) {
            fluxSink.tryEmitNext(response);
        }
    }

    /**
     * 完成 Flux（供子类使用）
     */
    protected void completeFlux() {
        if (fluxSink != null) {
            fluxSink.tryEmitComplete();
        }
    }
}
