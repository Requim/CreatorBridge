package cn.cqxy.newec.business.dto;

import cn.hutool.json.JSONUtil;
import lombok.Data;

import java.util.HashMap;
import java.util.Map;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/2/5 14:40
 * @description: TODO
 */
@Data
public class HookTaskDto {
    private Long task_id;
    private String task_name;
    private Integer daily_grass_count;
    private Integer secondary_reply_count;
    private Integer task_type;
    private Integer task_object;
    private Map<String, Object> task_parameters;
    private String time_range; // 可考虑用 List<String> 并用 @JsonDeserialize 处理
    private String douyin_id;
    private String douyin_name;

    // 构造函数（用于默认失败数据）
    public static HookTaskDto createDefault() {
        HookTaskDto dto = new HookTaskDto();
        dto.setTask_id(0L);
        dto.setTask_name("外骨骼ai任务");
        dto.setDaily_grass_count(16);
        dto.setSecondary_reply_count(4);
        dto.setTask_type(1);
        dto.setTask_object(1);
        dto.setTask_parameters(Map.of("product", "", "advantages", " ", "competitors", ""));
        dto.setTime_range("[\"00:00:00\", \"00:00:00\"]");
        dto.setDouyin_id(null);
        dto.setDouyin_name(null);
        return dto;
    }
}
