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

/**
 * @author luoxiaolong <luoxiaolong@kuaishou.com>
 * Created on 2025-09-01
 */
public class HiveSearchTool extends AbstractBaseTool<HiveSearchTool.HiveSearchToolInput> {
    private static final Logger log = LoggerFactory.getLogger(HiveSearchTool.class);

    private static String PARAMETERS = """
            {
                "type": "object",
                "properties": {
                    "query": {
                        "type": "string",
                        "description": "(required) 查询关键字"
                    },
                    "userName": {
                        "type": "string",
                        "description": "(required) 发起查询的用户名，拼音格式， e.g. luoxiaolong, zhangsan05"
                    }
                },
                "required": ["query","userName"]
            }
            """;

    @Override
    public ToolExecuteResult run(HiveSearchTool.HiveSearchToolInput input) {
        // 调用取数Agent，拿到queryVO

        log.info("HiveSearchTool execute start input.query：{} ,userName :{}", input.getQuery(), input.getUserName());
        String rep = HttpUtil.get(String.format("https://preonline-tg.test.gifshow.com/api/tgllm/search/hive?query=%s&userName=%s", input.getQuery(),
                input.getUserName()));
        log.info("HiveSearchTool return {}", rep);
        JSONObject jsonObject = JSONUtil.parseObj(rep);
        List<Object> results = jsonObject.getJSONArray("data").subList(0, 3);

        return new ToolExecuteResult(JSONUtil.toJsonStr(results));
    }

    @Override
    public String getServiceGroup() {
        return null;
    }

    @Override
    public String getName() {
        return "HiveSearchTool";
    }

    @Override
    public String getDescription() {
        return "根据搜索关键字查询最相关的hive表，返回库表名";
    }

    @Override
    public String getParameters() {
        return PARAMETERS;
    }

    @Override
    public Class<HiveSearchTool.HiveSearchToolInput> getInputType() {
        return HiveSearchTool.HiveSearchToolInput.class;
    }

    @Override
    public String getCurrentToolStateString() {
        return null;
    }

    @Override
    public void cleanup(String planId) {

    }

    public static class HiveSearchToolInput {
        private String query;
        private String userName;

        public String getQuery() {
            return query;
        }

        public void setQuery(String query) {
            this.query = query;
        }

        public String getUserName() {
            return userName;
        }

        public void setUserName(String userName) {
            this.userName = userName;
        }
    }
}
