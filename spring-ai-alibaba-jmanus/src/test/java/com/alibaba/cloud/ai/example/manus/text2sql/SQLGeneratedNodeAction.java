package com.alibaba.cloud.ai.example.manus.text2sql;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.ai.model.tool.DefaultToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.ai.tool.metadata.ToolMetadata;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.alibaba.cloud.ai.example.manus.planning.PlanningFactory;
import com.alibaba.cloud.ai.example.manus.planning.model.vo.ExecutionPlan;
import com.alibaba.cloud.ai.example.manus.tool.ToolCallBiFunctionDef;
import com.alibaba.cloud.ai.example.manus.tool.code.ToolExecuteResult;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.google.common.collect.Lists;

/**
 * @author luoxiaolong <luoxiaolong@kuaishou.com>
 * Created on 2025-08-29
 */
public class SQLGeneratedNodeAction implements NodeAction {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(SQLGeneratedNodeAction.class);


    private static final String SYSTEM_INFO_MESSAGE = """
            - SYSTEM INFORMATION:
            OS: {osName} {osVersion} ({osArch})
            
            - Current Date:
            {currentDateTime}
            
            - 你是个hive SQL 专家，你需要根据用户的描述生成SQL语句。
            
            - 历史步骤执行结果:
            {current_step_env_data}
            
            重要说明：
            1. 注意理解历史步骤执行结果，再结合用户问题，生成SQL语句。
            2. 生成的sql语句一定要符合hive SQL语法。
            3. 生成的SQL代码需要格式化，方便用户阅读。
            4. 直接生成SQL代码不用输出多余内容。
            """;


    private ChatModel chatModel;
    private ChatClient chatClient;

    private ToolCallBiFunctionDef<?> toolDefinition;

    private String agentInfo;

    public SQLGeneratedNodeAction(ChatModel chatModel, String model) {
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

        String query = state.value("query", String.class).orElse("");
        List<String> env = state.value("env", List.class).orElse(new ArrayList<>());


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
        variables.put("current_step_env_data", String.join("\n", env));

        SystemPromptTemplate sysTemplate = new SystemPromptTemplate(SYSTEM_INFO_MESSAGE);
        String systemInfo = sysTemplate.createMessage(variables).getText();
        SystemMessage thinkMessage = new SystemMessage(systemInfo);


        PromptTemplate envTemplate = new PromptTemplate(query);
        Message envMessage = envTemplate.createMessage(Map.of());

        List<Message> thinkMessages = Arrays.asList(thinkMessage, envMessage);

        ChatOptions chatOptions = OpenAiChatOptions.builder()
                .internalToolExecutionEnabled(false)
                .parallelToolCalls(false)
                .build();
        Prompt thinkPrompt = new Prompt(thinkMessages, chatOptions);
        ChatResponse chatResponse = this.chatClient.prompt(thinkPrompt)
                .call()
                .chatResponse();
        log.info(chatResponse.getResult().getOutput().getText());

        return Map.of("result_sql", chatResponse.getResult().getOutput().getText());
    }
}
