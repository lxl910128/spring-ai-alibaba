package com.alibaba.cloud.ai.example.manus.tool.mete;


import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.alibaba.cloud.ai.example.manus.tool.AbstractBaseTool;
import com.alibaba.cloud.ai.example.manus.tool.code.ToolExecuteResult;

import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;


public class UserRecentVisitTableTool extends AbstractBaseTool<UserRecentVisitTableTool.ToolInput> {
    private static final Logger log = LoggerFactory.getLogger(UserRecentVisitTableTool.class);


    private static String PARAMETERS = """
            {
                "type": "object",
                "properties": {
                    "userName": {
                        "type": "string",
                        "description": "(required) 需要查询的用户名，拼音格式， e.g. luoxiaolong, zhangsan05"
                    }
                },
                "required": ["userName"]
            }
            """;


    @Override
    public ToolExecuteResult run(ToolInput input) {
        // 调用取数Agent，拿到queryVO
        log.info("UserRecentVisitTableTool run input.userName: {}", input.getUserName());

        String rep = HttpUtil.get(String.format("https://preonline-tg.test.gifshow.com/api/tgllm/viewed/hive?userName=%s", input.getUserName()));
        log.info("UserRecentVisitTableTool return {}", rep);
        JSONObject jsonObject = JSONUtil.parseObj(rep);
        JSONArray array = jsonObject.getJSONArray("data");

        return new ToolExecuteResult(array.toString());
    }

    @Override
    public String getServiceGroup() {
        return null;
    }

    @Override
    public String getName() {
        return "UserRecentVisitTable";
    }

    @Override
    public String getDescription() {
        return "查询用户近期访问的hive表";
    }

    @Override
    public String getParameters() {
        return PARAMETERS;
    }

    @Override
    public Class<UserRecentVisitTableTool.ToolInput> getInputType() {
        return ToolInput.class;
    }

    @Override
    public String getCurrentToolStateString() {
        return null;
    }

    @Override
    public void cleanup(String planId) {

    }

    public static class ToolInput {
        private String userName;

        public String getUserName() {
            return userName;
        }

        public void setUserName(String userName) {
            this.userName = userName;
        }
    }


}
