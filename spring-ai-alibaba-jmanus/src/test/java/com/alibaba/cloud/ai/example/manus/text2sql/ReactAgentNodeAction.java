package com.alibaba.cloud.ai.example.manus.text2sql;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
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

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.alibaba.cloud.ai.example.manus.planning.PlanningFactory;
import com.alibaba.cloud.ai.example.manus.planning.model.vo.ExecutionPlan;
import com.alibaba.cloud.ai.example.manus.tool.PlanningTool;
import com.alibaba.cloud.ai.example.manus.tool.ToolCallBiFunctionDef;
import com.alibaba.cloud.ai.example.manus.tool.code.ToolExecuteResult;
import com.alibaba.cloud.ai.example.manus.tool.mete.HiveMetaTool;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.alibaba.fastjson.JSON;
import com.google.common.collect.Lists;

/**
 * @author luoxiaolong <luoxiaolong@kuaishou.com>
 * Created on 2025-08-29
 */
public class ReactAgentNodeAction implements NodeAction {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ReactAgentNodeAction.class);

    private static final String THINK_SYSTEM_MESSAGE = """
            <SystemInfo>
            %s
            </SystemInfo>
            
            <AgentInfo>
            %s
            </AgentInfo>
            """;

    private static final String SYSTEM_INFO_MESSAGE = """
            - SYSTEM INFORMATION:
            OS: {osName} {osVersion} ({osArch})
            
            - Current Date:
            {currentDateTime}
            
            {planStatus}
            
            - 当前要做的步骤要求(这个步骤是需要你完成的!用户原始需求里要求的，但当前步骤没有要求的，不需要在当前步骤完成，) :
            STEP {currentStepIndex} :{stepText}
            
            - 操作步骤说明:
            {extraParams}
            
            重要说明：
            1. 使用工具调用时，不需要额外的任何解释说明！
            2. 不要在工具调用前提供推理或描述！
            3. 做且只做当前要做的步骤要求中的内容
            4. 如果当前要做的步骤要求已经做完，则调用terminate工具来完成当前步骤。
            5. 用户原始需求 是用来有个全局认识的，不要在当前步骤中去完成这个用户原始需求。
            
            {parallelToolCallsResponse}
            """;

    private static final String THINK_ENV_MESSAGE = """
            - 当前步骤的环境信息:
            
            {current_step_env_data}
            """;

    private ChatModel chatModel;
    private ChatClient chatClient;

    private ToolCallBiFunctionDef<?> toolDefinition;

    private String agentInfo;

    public ReactAgentNodeAction(ChatModel chatModel, ToolCallBiFunctionDef<?> toolDefinition, String agentInfo) {
        this.chatModel = chatModel;
        this.chatClient = ChatClient.builder(this.chatModel)
                .defaultAdvisors(new SimpleLoggerAdvisor())
                .defaultOptions(DashScopeChatOptions.fromOptions(DashScopeChatOptions.builder()
                        .withModel("qwen-plus")
                        .withTemperature(0.7d)
                        .build())
                )
                .build();

        this.toolDefinition = toolDefinition;

        this.agentInfo = agentInfo;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        Integer stepIdx = state.value("stepIdx", Integer.class).orElse(0);
        String step = state.value("step", String.class).orElse("");
        ExecutionPlan plan = state.value("plan", ExecutionPlan.class).orElse(new ExecutionPlan("EMPTY_PLAN", "EMPTY_PLAN", "EMPTY_PLAN"));
        List<String> env = state.value("env", List.class).orElse(new ArrayList<>());

        // Create FunctionToolCallback for each tool
        FunctionToolCallback<?, ToolExecuteResult> functionToolcallback = FunctionToolCallback
                .builder(this.toolDefinition.getName(), this.toolDefinition)
                .description(this.toolDefinition.getDescription())
                .inputSchema(this.toolDefinition.getParameters())
                .inputType(this.toolDefinition.getInputType())
                .toolMetadata(ToolMetadata.builder().returnDirect(this.toolDefinition.isReturnDirect()).build())
                .build();
        toolDefinition.setCurrentPlanId(UUID.randomUUID().toString());
        toolDefinition.setRootPlanId(UUID.randomUUID().toString());
        log.info("Registering tool: {}", toolDefinition.getName());
        PlanningFactory.ToolCallBackContext functionToolcallbackContext = new PlanningFactory.ToolCallBackContext(functionToolcallback, toolDefinition);
        ToolCallback callback = functionToolcallbackContext.getToolCallback();

        // prompt

        // Get operating system information
        String osName = System.getProperty("os.name");
        String osVersion = System.getProperty("os.version");
        String osArch = System.getProperty("os.arch");

        // Get current date time, format as yyyy-MM-dd
        String currentDateTime = java.time.LocalDate.now().toString(); // Format as
        Map<String, Object> variables = new HashMap<>();
        variables.put("currentStepIndex", stepIdx);
        variables.put("stepText", step);
        variables.put("planStatus", plan.getPlanExecutionStateStringFormat(true));


        variables.put("osName", osName);
        variables.put("osVersion", osVersion);
        variables.put("osArch", osArch);
        variables.put("currentDateTime", currentDateTime);
        variables.put("extraParams", "");
        variables.put("parallelToolCallsResponse", "");

        SystemPromptTemplate sysTemplate = new SystemPromptTemplate(SYSTEM_INFO_MESSAGE);
        String systemInfo = sysTemplate.createMessage(variables).getText();
        SystemMessage thinkMessage = new SystemMessage(THINK_SYSTEM_MESSAGE.formatted(systemInfo, this.agentInfo));


        PromptTemplate envTemplate = new PromptTemplate(THINK_ENV_MESSAGE);
        Message envMessage = envTemplate.createMessage(Map.of("current_step_env_data", String.join("\n", env)));

        List<Message> thinkMessages = Arrays.asList(thinkMessage, envMessage);

        ChatOptions chatOptions = OpenAiChatOptions.builder()
                .internalToolExecutionEnabled(false)
                .parallelToolCalls(false)
                .build();
        Prompt thinkPrompt = new Prompt(thinkMessages, chatOptions);
        ChatResponse chatResponse = this.chatClient.prompt(thinkPrompt)
                .toolCallbacks(Lists.newArrayList(callback))
                .call()
                .chatResponse();


        // Use merged content from streaming handler

        ToolExecutionResult result = DefaultToolCallingManager.builder().build().executeToolCalls(thinkPrompt, chatResponse);
        ToolResponseMessage toolResponseMessage = (ToolResponseMessage) result.conversationHistory()
                .get(result.conversationHistory().size() - 1);
        String toolsRet = toolResponseMessage.getResponses()
                .get(toolResponseMessage.getResponses().size() - 1)
                .responseData();


        env.add(String.format("""
                step %s
                问题：%s
                结果：%s
                """, stepIdx, step, JSON.parseObject(toolsRet).getString("output"))
        );

        return Map.of("env", env);
    }
}
