//package com.lb.aiagent.demo.invoke;
//
//import dev.langchain4j.community.model.dashscope.QwenChatModel;
//import dev.langchain4j.model.chat.ChatLanguageModel;
//
///**
// * LangChain4J调用DashScope大模型
// * 如需使用Ollama，请参考OllamaAiInvoke.java示例
// */
//public class LangChainAiInvoke {
//
//    public static void main(String[] args) {
//        // DashScope模型调用
//         ChatLanguageModel qwenChatModel = QwenChatModel.builder()
//                 .apiKey(TestApiKey.API_KEY)
//                 .modelName("qwen-max")
//                 .build();
//         String answer = qwenChatModel.chat("我是程序员鱼皮，这是编程导航 codefather.cn 的 AI 超级智能体原创项目");
//         System.out.println(answer);
//
//        System.out.println("此示例已注释，请使用OllamaAiInvoke.java进行本地模型调用");
//    }
//}
