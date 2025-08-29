package com.alibaba.cloud.ai.example.manus.text2sql;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.alibaba.cloud.ai.example.manus.planning.model.vo.ExecutionPlan;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;

/**
 * @author luoxiaolong <luoxiaolong@kuaishou.com>
 * Created on 2025-08-29
 */
public class StepStartNodeAction implements NodeAction {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(StepStartNodeAction.class);


    protected final Pattern pattern = Pattern.compile("^\\s*\\[([^\\]]+)\\]");

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        ExecutionPlan plan = state.value("plan", ExecutionPlan.class).orElse(new ExecutionPlan("EMPTY_PLAN", "EMPTY_PLAN", "EMPTY_PLAN"));
        int currentStep = state.value("stepIdx", 0);
        log.info("StepStartNodeAction plan: {} , total step:{} ,  Current step :{}", plan.getTitle(), plan.getTotalStepCount(), currentStep);
        for (int i = 0; i < plan.getTotalStepCount(); i++) {
            if (i == currentStep) {
                log.info("StepNodeAction current step:{}", plan.getAllSteps().get(i));

                return Map.of("stepKey", getStepFromStepReq(plan.getAllSteps().get(i).getStepRequirement()),
                        "step", plan.getAllSteps().get(i).getStepRequirement(),
                        "stepIdx", currentStep
                );
            }
        }
        return Map.of("stepKey", "END");
    }


    protected String getStepFromStepReq(String stepRequirement) {
        Matcher matcher = pattern.matcher(stepRequirement);
        if (matcher.find()) {
            return matcher.group(1).trim().toLowerCase();
        }
        return "DEFAULT_AGENT";
    }
}
