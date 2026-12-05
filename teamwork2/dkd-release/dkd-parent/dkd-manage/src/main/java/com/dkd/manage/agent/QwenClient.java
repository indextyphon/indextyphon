package com.dkd.manage.agent;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 千问（DashScope OpenAI 兼容端点）客户端
 *
 * 相比初版，增加了三处容错：
 * 1. base-url 智能补全：yml 里写域名、写 /compatible-mode、写全路径都能用
 * 2. 404 时把「实际请求的 URL + model」打出来，避免再靠猜
 * 3. 400 且提示 response_format 不支持时，去掉该参数自动重试一次
 */
@Component
public class QwenClient {

    private static final Logger log = LoggerFactory.getLogger(QwenClient.class);

    @Value("${ai.qwen.base-url}")
    private String baseUrl;

    @Value("${ai.qwen.api-key}")
    private String apiKey;

    @Value("${ai.qwen.model:qwen-plus}")
    private String model;

    /** 默认给到 60 秒：qwen3 系默认开思维链，30 个货道的 JSON 输出，8 秒必然超时 */
    @Value("${ai.qwen.timeout-ms:60000}")
    private int timeoutMs;

    /** 关闭思维链。qwen3 系有效，老模型传了也无害；若网关报 unknown parameter 设成 false 即可 */
    @Value("${ai.qwen.disable-thinking:true}")
    private boolean disableThinking;

    public String getModel() {
        return model;
    }

    /** 规范化出真正要请求的地址 */
    public String endpoint() {
        String u = baseUrl == null ? "" : baseUrl.trim();
        if (u.isEmpty()) {
            return "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions";
        }
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            u = "https://" + u;
        }
        while (u.endsWith("/")) {
            u = u.substring(0, u.length() - 1);
        }
        if (u.endsWith("/chat/completions")) {
            return u;
        }
        if (!u.contains("/compatible-mode")) {
            u = u + "/compatible-mode";
        }
        if (!u.matches(".*?/v\\d+$")) {
            u = u + "/v1";
        }
        return u + "/chat/completions";
    }

    /** 返回结构：content + token 用量 */
    public QwenResponse chat(String systemPrompt, String userPrompt) {
        boolean withThinkingParam = disableThinking;
        boolean withJsonFormat = true;

        JSONObject body = buildBody(systemPrompt, userPrompt, withJsonFormat, withThinkingParam);
        RawResp resp = post(body);

        // 网关不认 enable_thinking：去掉再来一次
        if (resp.status == 400 && resp.body != null && resp.body.contains("enable_thinking")) {
            log.warn("千问不支持 enable_thinking 参数，去掉该参数重试");
            withThinkingParam = false;
            body = buildBody(systemPrompt, userPrompt, withJsonFormat, withThinkingParam);
            resp = post(body);
        }

        // 有些模型/版本不认 response_format=json_object，去掉再试一次
        if (resp.status == 400 && resp.body != null
                && (resp.body.contains("response_format") || resp.body.contains("json_object"))) {
            log.warn("千问不支持 response_format=json_object，去掉该参数重试");
            withJsonFormat = false;
            body = buildBody(systemPrompt, userPrompt, withJsonFormat, withThinkingParam);
            resp = post(body);
        }

        if (resp.status == 404) {
            throw new RuntimeException(
                    "千问 404：地址或模型名对不上。当前 model=" + model
                            + "，实际请求 URL=" + endpoint()
                            + "。公共端点用 qwen-plus；专属实例要和你部署的模型名完全一致。"
                            + "响应=" + resp.body);
        }
        if (resp.status == 401 || resp.status == 403) {
            throw new RuntimeException(
                    "千问鉴权失败 HTTP " + resp.status + "：api-key 无效或未生效，响应=" + resp.body);
        }
        if (resp.status != 200) {
            throw new RuntimeException("千问返回异常 HTTP " + resp.status + "：" + resp.body);
        }

        JSONObject json = JSON.parseObject(resp.body);
        JSONArray choices = json.getJSONArray("choices");
        if (choices == null || choices.isEmpty()) {
            throw new RuntimeException("千问返回无 choices：" + resp.body);
        }
        String content = choices.getJSONObject(0).getJSONObject("message").getString("content");

        QwenResponse result = new QwenResponse();
        result.setContent(content);
        JSONObject usage = json.getJSONObject("usage");
        if (usage != null) {
            result.setTokenInput(usage.getIntValue("prompt_tokens"));
            result.setTokenOutput(usage.getIntValue("completion_tokens"));
        }
        return result;
    }

    private JSONObject buildBody(String systemPrompt, String userPrompt,
                                 boolean withJsonFormat, boolean withThinkingParam) {
        JSONObject body = new JSONObject();
        body.put("model", model);
        body.put("temperature", 0.2);
        // 关键：qwen3 系默认会先"思考"再输出，30 条建议能拖到 30 秒以上
        if (withThinkingParam) {
            body.put("enable_thinking", false);
        }
        if (withJsonFormat) {
            JSONObject fmt = new JSONObject();
            fmt.put("type", "json_object");
            body.put("response_format", fmt);
        }

        JSONArray messages = new JSONArray();
        JSONObject sys = new JSONObject();
        sys.put("role", "system");
        sys.put("content", systemPrompt);
        JSONObject usr = new JSONObject();
        usr.put("role", "user");
        usr.put("content", userPrompt);
        messages.add(sys);
        messages.add(usr);
        body.put("messages", messages);
        return body;
    }

    private RawResp post(JSONObject body) {
        String url = endpoint();
        long t0 = System.currentTimeMillis();
        log.info("调用千问：url={}, model={}, timeout={}ms, disableThinking={}",
                url, model, timeoutMs, disableThinking);
        try (HttpResponse resp = HttpRequest.post(url)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .body(body.toJSONString())
                .timeout(timeoutMs)
                .execute()) {
            RawResp r = new RawResp();
            r.status = resp.getStatus();
            r.body = resp.body();
            if (r.status != 200) {
                log.warn("千问非 200：status={}, body={}", r.status, r.body);
            }
            log.info("千问返回：status={}, 耗时={}ms", r.status, System.currentTimeMillis() - t0);
            return r;
        } catch (cn.hutool.http.HttpException ex) {
            long cost = System.currentTimeMillis() - t0;
            String msg = ex.getMessage() == null ? "" : ex.getMessage();
            log.warn("千问请求异常，耗时={}ms，msg={}", cost, msg);
            if (msg.contains("timed out") || msg.contains("Timeout") || msg.contains("timeout")) {
                throw new RuntimeException(
                        "千问响应超时：已等待 " + cost + "ms（当前 ai.qwen.timeout-ms=" + timeoutMs + "）。"
                                + "专属实例 + qwen3 思维链模型输出 30 条建议容易超过 20 秒，"
                                + "可调大 timeout-ms、关闭 disable-thinking，或换公共端点", ex);
            }
            throw new RuntimeException("千问请求失败：" + msg, ex);
        }
    }

    private static class RawResp {
        int status;
        String body;
    }

    public static class QwenResponse {
        private String content;
        private Integer tokenInput;
        private Integer tokenOutput;

        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
        public Integer getTokenInput() { return tokenInput; }
        public void setTokenInput(Integer tokenInput) { this.tokenInput = tokenInput; }
        public Integer getTokenOutput() { return tokenOutput; }
        public void setTokenOutput(Integer tokenOutput) { this.tokenOutput = tokenOutput; }
    }
}
