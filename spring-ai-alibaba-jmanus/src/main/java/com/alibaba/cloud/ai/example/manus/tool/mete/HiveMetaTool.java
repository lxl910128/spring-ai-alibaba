package com.alibaba.cloud.ai.example.manus.tool.mete;


import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.commons.collections4.CollectionUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.alibaba.cloud.ai.example.manus.tool.AbstractBaseTool;
import com.alibaba.cloud.ai.example.manus.tool.ToolPromptManager;
import com.alibaba.cloud.ai.example.manus.tool.code.ToolExecuteResult;

import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;


public class HiveMetaTool extends AbstractBaseTool<HiveMetaTool.HiveMetaToolInput> {
    private static final Logger log = LoggerFactory.getLogger(HiveMetaTool.class);


    private static String PARAMETERS = """
            {
             	"type": "object",
             	"properties": {
             		"dbTableName": {
             			"type": "array",
             			"description": "需要查询的hive库表名的列表，格式为字符串数组，库表名的格式为'{db}.{table}' e.g. ks_data_factory.dp_mdc_hive_info",
             			"items": {
             				"type": "string"
             			}
             		}
             	},
             	"required": ["dbTableName"]
            }
            """;


    @Override
    public ToolExecuteResult run(HiveMetaToolInput input) {
        // 调用取数Agent，拿到queryVO
        log.info("HiveMetaTool run input.dbTableName: {}", String.join(";", input.dbTableName));

        String rep = HttpUtil.post("https://preonline-tg.test.gifshow.com/api/tgllm/hive/meta/info", JSONUtil.toJsonStr(input.getDbTableName()));
        log.info("HiveMetaTool return {}", rep);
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
        return "HiveMetaTool";
    }

    @Override
    public String getDescription() {
        return "根据hive的库表名批量查询表的基本信息，包括字段信息，中文名，描述信息等";
    }

    @Override
    public String getParameters() {
        return PARAMETERS;
    }

    @Override
    public Class<HiveMetaTool.HiveMetaToolInput> getInputType() {
        return HiveMetaToolInput.class;
    }

    @Override
    public String getCurrentToolStateString() {
        return null;
    }

    @Override
    public void cleanup(String planId) {

    }

    public static class HiveMetaToolInput {
        private List<String> dbTableName;

        public List<String> getDbTableName() {
            return dbTableName;
        }

        public void setDbTableName(List<String> dbTableName) {
            this.dbTableName = dbTableName;
        }
    }


}
