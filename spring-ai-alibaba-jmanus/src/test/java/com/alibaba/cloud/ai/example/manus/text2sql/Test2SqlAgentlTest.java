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

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.example.manus.planning.model.vo.ExecutionPlan;
import com.alibaba.cloud.ai.example.manus.planning.model.vo.ExecutionStep;
import com.alibaba.cloud.ai.example.manus.tool.mete.HiveMetaTool;
import com.alibaba.cloud.ai.example.manus.tool.mete.HiveSearchTool;
import com.alibaba.cloud.ai.example.manus.tool.mete.UserRecentVisitTableTool;
import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.GraphRepresentation;
import com.alibaba.cloud.ai.graph.KeyStrategy;
import com.alibaba.cloud.ai.graph.KeyStrategyFactory;
import com.alibaba.cloud.ai.graph.KeyStrategyFactoryBuilder;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.google.common.collect.Lists;

@EnabledIfEnvironmentVariable(named = "AI_DASHSCOPE_API_KEY", matches = ".+")
class Test2SqlAgentlTest {

    private DashScopeChatModel chatModel;

    private Logger log = LoggerFactory.getLogger(Test2SqlAgentlTest.class);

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
        // state.updateState(Map.of("query", "根据以下描述生成hive SQL代码，电商场景下首次支付宝后付支付时间距最后支付宝后付支付时间间隔小于2天的人群。"));
        state.updateState(Map.of("query", "根据以下描述生成hive SQL代码，从ks_data.ks_plateco.dw_app_ad_merchant_seller_profile_df中查询出用户ID为123456789的用户的支付宝后付支付时间，并计算出距最后一次支付宝后付支付时间的间隔天数。"));
        PlanNodeAction action = new PlanNodeAction(this.chatModel);
        Map<String, Object> ret = action.apply(state);
        System.out.println(ret);
    }

    @Test
    public void testNodeAction() throws Exception {
        /*KeyStrategyFactory keyStrategyFactory = new KeyStrategyFactoryBuilder()
                .defaultStrategy(KeyStrategy.REPLACE)
                .addStrategy("step")
                .addStrategy("stepIdx")
                .addStrategy("query")
                .addStrategy("plan")
                .addStrategy("env", KeyStrategy.APPEND)
                .build();*/

        Map<String, Object> stateMap = new HashMap<>();
        stateMap.put("query", "根据以下描述生成hive SQL代码，电商场景下首次支付宝后付支付时间距最后支付宝后付支付时间间隔小于2天的人群。");
        ExecutionStep step1 = new ExecutionStep();
        step1.setStepRequirement("[HIVE_RETRIEVE_AGENT] 搜索与电商场景下支付宝后付支付相关的用户交易表");
        step1.setTerminateColumns("步骤,代理,描述");

        ExecutionStep step2 = new ExecutionStep();
        step2.setStepRequirement("[HIVE_META_AGENT] 获取用户交易表的元数据信息");
        step2.setTerminateColumns("步骤,代理,描述");


        ExecutionStep step3 = new ExecutionStep();
        step3.setStepRequirement("[HIVE_SQL_GENERATED_AGENT] 根据元数据信息生成查询用户首次和最后支付宝后付支付时间的SQL代码");
        step3.setTerminateColumns("步骤,代理,描述");


        ExecutionPlan plan = new ExecutionPlan(UUID.randomUUID().toString(), UUID.randomUUID().toString(), "生成筛选特定用户群体的SQL代码计划");
        plan.addStep(step1);
        plan.addStep(step2);
        plan.addStep(step3);

        stateMap.put("step", "[HIVE_RETRIEVE_AGENT] 搜索与电商场景下支付宝后付支付相关的用户交易表");
        stateMap.put("stepIdx", 0);
        stateMap.put("plan", plan);


        String hiveSearchTool = """
                你是一位专业hive表搜索引擎。
                
                用 HiveSearchTool 工具来搜索用户可能需要的hive表。
                
                
                注意：理解用户提问的根本意图，提取合适的关键词找可能使用的hive表。
                """;

        ReactAgentNodeAction act = new ReactAgentNodeAction(this.chatModel, new HiveSearchTool(), hiveSearchTool);
        Map<String, Object> env = act.apply(new OverAllState(stateMap));
        stateMap.putAll(env);


        stateMap.put("step", "[HIVE_META_AGENT] 获取用户交易表的元数据信息");
        stateMap.put("stepIdx", 1);
        stateMap.put("plan", plan);


        String hiveMetaTool = """
                你是一位专业hive表元数据查询引起。
                
                用 HiveMetaTool 工具来hive表基础信息，基础信息包括。
                
                
                注意：从上下问题提取hive表的库名，表名。
                """;

        ReactAgentNodeAction act2 = new ReactAgentNodeAction(this.chatModel, new HiveMetaTool(), hiveMetaTool);
        Map<String, Object> env2 = act2.apply(new OverAllState(stateMap));
        log.info("env2: {}", env2);


        SQLGeneratedNodeAction act3 = new SQLGeneratedNodeAction(this.chatModel, "qwen3-coder-plus");
        act3.apply(new OverAllState(stateMap));


    }

    @Test
    public void testPlanNodeAction2() throws Exception {
        KeyStrategyFactory keyStrategyFactory = new KeyStrategyFactoryBuilder()
                .defaultStrategy(KeyStrategy.REPLACE)
                .addStrategy("step")
                .addStrategy("stepKey")
                .addStrategy("stepIdx")
                .addStrategy("query")
                .addStrategy("plan")
                .addStrategy("env", KeyStrategy.APPEND)
                .build();


        String hiveSearchTool = """
                你是一位专业hive表搜索引擎。
                
                用 HiveSearchTool 工具来搜索用户可能需要的hive表。
                
                
                注意：理解用户提问的根本意图，提取合适的关键词找可能使用的hive表。
                """;
        String hiveMetaTool = """
                你是一位专业hive表元数据查询引擎。
                
                用 HiveMetaTool 工具来hive表基础信息，返回的基础信息包括库名，表名，表描述，所有列信息，列信息有列名，列类型，列注释。
                
                
                注意：从过往的步骤以及上下文中提取hive表的库名，表名。
                """;


        String userRecentVisitTableTool = """
                你是一个管理用户行为画像的引擎。
                
                用 UserRecentVisitTable 工具来查询用户近期访问过的hive库表名，库表名格式为'db.table'。
                
                
                注意：从上下文中提取本次对话的用户名。
                """;


        var workflowParent = new StateGraph(keyStrategyFactory)
                .addNode("PLAN_NODE", node_async(new PlanNodeAction(this.chatModel)))
                .addNode("STEP_START_NODE", node_async(new StepStartNodeAction()))
                .addNode("STEP_END_NODE", node_async(new StepEndNodeAction()))
                .addNode("HIVE_SQL_GENERATED_AGENT", node_async(new SQLGeneratedNodeAction(this.chatModel, "qwen3-coder-plus")))
                .addNode("HIVE_META_AGENT", node_async(new ReactAgentNodeAction(this.chatModel, new HiveMetaTool(), hiveMetaTool)))
                .addNode("HIVE_RETRIEVE_AGENT", node_async(new ReactAgentNodeAction(this.chatModel, new HiveSearchTool(), hiveSearchTool)))

                .addNode("USER_RECENT_VISIT_TABLE", node_async(new ReactAgentNodeAction(this.chatModel, new UserRecentVisitTableTool(), userRecentVisitTableTool)))

                .addNode("DEFAULT_AGENT", node_async(new DefaultNodeAction(this.chatModel, "qwen-plus")))

                .addEdge(START, "PLAN_NODE")
                .addEdge("PLAN_NODE", "STEP_START_NODE")
                .addConditionalEdges("STEP_START_NODE",
                        edge_async(state -> state.value("stepKey", String.class).orElse("default_agent")),
                        Map.of("default_agent", "DEFAULT_AGENT",
                                "hive_sql_generated_agent", "HIVE_SQL_GENERATED_AGENT",
                                "hive_meta_agent", "HIVE_META_AGENT",
                                "hive_retrieve_agent", "HIVE_RETRIEVE_AGENT",
                                "user_recent_visit_table", "USER_RECENT_VISIT_TABLE",
                                "END", END))


                .addEdge("DEFAULT_AGENT", "STEP_END_NODE")
                .addEdge("HIVE_SQL_GENERATED_AGENT", "STEP_END_NODE")
                .addEdge("HIVE_META_AGENT", "STEP_END_NODE")
                .addEdge("HIVE_RETRIEVE_AGENT", "STEP_END_NODE")
                .addEdge("USER_RECENT_VISIT_TABLE", "STEP_END_NODE")

                .addEdge("STEP_END_NODE", "STEP_START_NODE");

        CompiledGraph app = workflowParent.compile();
        GraphRepresentation graphRepresentation = workflowParent.getGraph(GraphRepresentation.Type.PLANTUML,
                "workflow graph");
        System.out.println("\n\n");
        System.out.println(graphRepresentation.content());
        System.out.println("\n\n");

        String query = "prem.marketing_knowhub_dwd_seller_order这个表，给定商家包 packageId，统计商家包中商家的价格带及对应销量的统计，具体来说，给定多个价格区间，例如100-500， 1000-2000等等；返回在这些价格区间内的销量分布：价格区间内的销量总数以及占总体销量的占比";

        Optional<OverAllState> result = app.invoke(Map.of(
                "query", query,
                "env", Lists.newArrayList("userName: luoxiaolong", "用户的最终需求: " + query)
        ));
        log.info("result: {}", result.isPresent());

    }

}
