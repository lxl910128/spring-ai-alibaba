package com.alibaba.cloud.ai.example.manus.text2sql;

import java.util.List;
import java.util.Map;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.alibaba.cloud.ai.example.manus.planning.model.vo.ExecutionPlan;
import com.alibaba.cloud.ai.example.manus.tool.PlanningTool;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;

/**
 * @author luoxiaolong <luoxiaolong@kuaishou.com>
 * Created on 2025-08-29
 */
public class ReactAgentNodeAction implements NodeAction {

    private ChatModel chatModel;
    private ChatClient chatClient;

    public ReactAgentNodeAction(ChatModel chatModel, String request) {
        this.chatModel = chatModel;
        this.chatModel = chatModel;
        this.chatClient = ChatClient.builder(this.chatModel)
                .defaultAdvisors(new SimpleLoggerAdvisor())
                .defaultOptions(DashScopeChatOptions.fromOptions(DashScopeChatOptions.builder()
                        .withModel("qwen-plus")
                        .withTemperature(0.7d)
                        .build())
                )
                .build();
    }

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {

        // think

    }
}
