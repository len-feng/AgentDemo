package com.tianji.agentdemo.tool;

/**
 * 工具执行结果封装。
 */
public class ToolResult {

    /** 是否执行成功 */
    private boolean success;

    /** 成功时的输出 */
    private String output;

    /** 失败时的错误信息 */
    private String errorMessage;

    public ToolResult() {
    }

    public ToolResult(boolean success, String output, String errorMessage) {
        this.success = success;
        this.output = output;
        this.errorMessage = errorMessage;
    }

    /** 创建成功结果 */
    public static ToolResult ok(String output) {
        return new ToolResult(true, output, null);
    }

    /** 创建失败结果 */
    public static ToolResult fail(String errorMessage) {
        return new ToolResult(false, null, errorMessage);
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
