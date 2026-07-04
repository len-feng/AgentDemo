package com.tianji.agentdemo.agent;

/**
 * Agent 执行结果封装。
 */
public class AgentResult {

    /** 是否执行成功 */
    private boolean success;

    /** 成功时的输出内容 */
    private String output;

    /** 失败时的错误信息 */
    private String errorMessage;

    public AgentResult() {
    }

    public AgentResult(boolean success, String output, String errorMessage) {
        this.success = success;
        this.output = output;
        this.errorMessage = errorMessage;
    }

    /** 创建成功结果 */
    public static AgentResult ok(String output) {
        return new AgentResult(true, output, null);
    }

    /** 创建失败结果 */
    public static AgentResult fail(String errorMessage) {
        return new AgentResult(false, null, errorMessage);
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getOutput() {
        return output;
    }

    public void setOutput(String output) {
        this.output = output;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
