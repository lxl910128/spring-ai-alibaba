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
public class StepEndNodeAction implements NodeAction {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(StepEndNodeAction.class);


    protected final Pattern pattern = Pattern.compile("^\\s*\\[([^\\]]+)\\]");

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        int currentStep = state.value("stepIdx", 0);
        currentStep++;
        return Map.of("stepIdx", currentStep);
    }


    protected String getStepFromStepReq(String stepRequirement) {
        Matcher matcher = pattern.matcher(stepRequirement);
        if (matcher.find()) {
            return matcher.group(1).trim().toLowerCase();
        }
        return "DEFAULT_AGENT";
    }
}
