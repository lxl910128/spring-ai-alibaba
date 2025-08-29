/*
 * Copyright 2024-2025 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.alibaba.cloud.ai.example.manus.text2sql;

import static com.alibaba.cloud.ai.graph.StateGraph.END;
import static com.alibaba.cloud.ai.graph.StateGraph.START;
import static com.alibaba.cloud.ai.graph.action.AsyncEdgeAction.edge_async;
import static com.alibaba.cloud.ai.graph.action.AsyncNodeAction.node_async;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;


import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.KeyStrategy;
import com.alibaba.cloud.ai.graph.KeyStrategyFactory;
import com.alibaba.cloud.ai.graph.KeyStrategyFactoryBuilder;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.StateGraph;

@EnabledIfEnvironmentVariable(named = "AI_DASHSCOPE_API_KEY", matches = ".+")
class Test2SqlAgentlTest {

    private DashScopeChatModel chatModel;

    @BeforeEach
    void setUp() {
        // Create DashScopeApi instance using the API key from environment variable
        DashScopeApi dashScopeApi = DashScopeApi.builder().apiKey("sk-d368e7be41844bef9d2a852bfe169257").build();

        // Create DashScope ChatModel instance
        this.chatModel = DashScopeChatModel.builder().dashScopeApi(dashScopeApi).build();
    }

    @Test
    public void testPlanNodeAction() throws Exception {

        OverAllState state = new OverAllState();
        state.updateState(Map.of("query", "根据以下描述生成hive SQL代码，电商场景下首次支付宝后付支付时间距最后支付宝后付支付时间间隔小于2天的人群。"));
        PlanNodeAction action = new PlanNodeAction(this.chatModel);
        Map<String, Object> ret = action.apply(state);
        System.out.println(ret);
    }

    @Test
    public void testPlanNodeAction2() throws Exception {
        KeyStrategyFactory keyStrategyFactory = new KeyStrategyFactoryBuilder().defaultStrategy(KeyStrategy.REPLACE)
                .addStrategy("messages")
                .build();

        var workflowParent = new StateGraph(keyStrategyFactory)
                .addNode("PLAN_NODE", node_async(new PlanNodeAction(this.chatModel)))
                .addNode("STEP_START_NODE", node_async(new StepStartNodeAction()))
                .addNode("STEP_END_NODE", node_async(new StepEndNodeAction()))
                .addNode("HIVE_SQL_GENERATED_AGENT", node_async(new PlanNodeAction(this.chatModel)))
                .addNode("HIVE_META_AGENT", node_async(new PlanNodeAction(this.chatModel)))
                .addNode("HIVE_RETRIEVE_AGENT", node_async(new PlanNodeAction(this.chatModel)))
                .addNode("SUMMARY_AGENT", node_async(new PlanNodeAction(this.chatModel)))
                .addNode("DEFAULT_AGENT", node_async(new PlanNodeAction(this.chatModel)))

                .addEdge(START, "PLAN_NODE")
                .addEdge("PLAN_NODE", "STEP_START_NODE")
                .addConditionalEdges("STEP_START_NODE",
                        edge_async(state -> state.value("step", String.class).orElse("DEFAULT_AGENT")),
                        Map.of("DEFAULT_AGENT", "DEFAULT_AGENT",
                                "HIVE_SQL_GENERATED_AGENT", "HIVE_SQL_GENERATED_AGENT",
                                "HIVE_META_AGENT", "HIVE_META_AGENT",
                                "HIVE_RETRIEVE_AGENT", "HIVE_RETRIEVE_AGENT",
                                "END", "SUMMARY_AGENT"))


                .addEdge("DEFAULT_AGENT", "STEP_END_NODE")
                .addEdge("HIVE_SQL_GENERATED_AGENT", "STEP_END_NODE")
                .addEdge("HIVE_META_AGENT", "STEP_END_NODE")
                .addEdge("HIVE_RETRIEVE_AGENT", "STEP_END_NODE")

                .addEdge("STEP_END_NODE", "STEP_START_NODE")
                .addEdge("SUMMARY_AGENT", END);
    }

}
