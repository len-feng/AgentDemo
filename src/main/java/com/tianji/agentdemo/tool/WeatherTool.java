package com.tianji.agentdemo.tool;

import lombok.extern.slf4j.Slf4j;

import java.util.Map;

/**
 * 天气工具（Mock 实现）。
 * 根据城市名生成模拟的天气数据，包括温度、天气状况、湿度、风力。
 * 可替换为真实天气 API（如和风天气、OpenWeather 等）。
 */
@Slf4j
public class WeatherTool implements Tool {

    @Override
    public String getName() {
        return "weather";
    }

    @Override
    public String getDescription() {
        return "查询指定城市的天气信息";
    }

    @Override
    public Map<String, Object> getParametersSchema() {
        return Map.of(
            "type", "object",
            "properties", Map.of(
                "city", Map.of(
                    "type", "string",
                    "description", "城市名称，例如 北京、上海、深圳"
                )
            ),
            "required", java.util.List.of("city")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> parameters) {
        String city = (String) parameters.get("city");
        log.info("[weather] 查询天气 | city={}", city);
        if (city == null || city.isBlank()) {
            log.warn("[weather] 参数为空");
            return ToolResult.fail("city 参数不能为空");
        }
        ToolResult result = ToolResult.ok(mockWeather(city));
        log.info("[weather] 查询完成（Mock） | city={}", city);
        return result;
    }

    /** 生成模拟天气数据（基于城市名哈希值的确定性模拟） */
    private String mockWeather(String city) {
        String[] conditions = {"晴", "多云", "阴", "小雨", "阵雨"};
        int temp = 15 + (city.hashCode() & 0xF);                       // 温度 15~30°C
        String condition = conditions[Math.abs(city.hashCode()) % conditions.length];
        return String.format(
            "%s 当前天气:\n温度: %d°C\n天气: %s\n湿度: %d%%\n风力: %d级\n（Mock 数据）",
            city, temp, condition,
            40 + Math.abs(city.hashCode()) % 40,      // 湿度 40%~79%
            1 + Math.abs(city.hashCode()) % 4          // 风力 1~4 级
        );
    }
}
