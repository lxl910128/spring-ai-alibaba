package com.alibaba.cloud.ai.example.manus.text2sql;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.ai.openai.OpenAiChatOptions;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.alibaba.cloud.ai.example.manus.tool.ToolCallBiFunctionDef;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;

/**
 * @author luoxiaolong <luoxiaolong@kuaishou.com>
 * Created on 2025-08-29
 */
public class DefaultNodeAction implements NodeAction {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DefaultNodeAction.class);


    private static final String SYSTEM_INFO_MESSAGE = """
            - SYSTEM INFORMATION:
            OS: {osName} {osVersion} ({osArch})
            
            - Current Date:
            {currentDateTime}
            
            - 一个多功能默认代理，适合处理文本生成任务
            
            - 当前要做的步骤要求(这个步骤是需要你完成的!用户原始需求里要求的，但当前步骤没有要求的，不需要在当前步骤完成，) :
            STEP {currentStepIndex} :{stepText}
            
            重要说明：
            1. 注意回答结合历史步骤执行结果
            """;

    private static final String THINK_ENV_MESSAGE = """
            - 当前步骤的环境信息:
            
            {current_step_env_data}
            """;


    private ChatModel chatModel;
    private ChatClient chatClient;

    private ToolCallBiFunctionDef<?> toolDefinition;

    private String agentInfo;

    public DefaultNodeAction(ChatModel chatModel, String model) {
        this.chatModel = chatModel;
        this.chatClient = ChatClient.builder(this.chatModel)
                .defaultAdvisors(new SimpleLoggerAdvisor())
                .defaultOptions(DashScopeChatOptions.fromOptions(DashScopeChatOptions.builder()
                        .withModel(model)
                        .withTemperature(0.7d)
                        .build())
                )
                .build();
    }

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {

        List<String> env = state.value("env", List.class).orElse(new ArrayList<>());
        Integer stepIdx = state.value("stepIdx", Integer.class).orElse(0);
        String step = state.value("step", String.class).orElse("");


        // prompt

        // Get operating system information
        String osName = System.getProperty("os.name");
        String osVersion = System.getProperty("os.version");
        String osArch = System.getProperty("os.arch");

        // Get current date time, format as yyyy-MM-dd
        String currentDateTime = java.time.LocalDate.now().toString(); // Format as
        Map<String, Object> variables = new HashMap<>();
        variables.put("osName", osName);
        variables.put("osVersion", osVersion);
        variables.put("osArch", osArch);
        variables.put("currentDateTime", currentDateTime);
        variables.put("currentStepIndex", stepIdx);
        variables.put("stepText", step);

        SystemPromptTemplate sysTemplate = new SystemPromptTemplate(SYSTEM_INFO_MESSAGE);
        String systemInfo = sysTemplate.createMessage(variables).getText();
        SystemMessage thinkMessage = new SystemMessage(systemInfo);


        PromptTemplate envTemplate = new PromptTemplate(THINK_ENV_MESSAGE);
        Message envMessage = envTemplate.createMessage(Map.of("current_step_env_data", String.join("\n", env)));


        List<Message> thinkMessages = Arrays.asList(thinkMessage, envMessage);

        ChatOptions chatOptions = OpenAiChatOptions.builder()
                .internalToolExecutionEnabled(false)
                .parallelToolCalls(false)
                .build();
        Prompt thinkPrompt = new Prompt(thinkMessages, chatOptions);
        ChatResponse chatResponse = this.chatClient.prompt(thinkPrompt)
                .call()
                .chatResponse();
        log.info(chatResponse.getResult().toString());


        env.add(String.format("""
                step %s
                问题：%s
                结果：%s
                """, stepIdx, step, chatResponse.getResult().toString())
        );

        return Map.of("env", env);
    }
}
