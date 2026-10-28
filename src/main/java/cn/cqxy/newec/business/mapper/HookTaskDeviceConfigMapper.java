package cn.cqxy.newec.business.mapper;

    
    


import cn.cqxy.newec.business.entity.HookTaskDeviceConfig;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;


/**
 * 高级钩子任务对应的设备配置Mapper接口
 */
@Mapper
public interface HookTaskDeviceConfigMapper extends BaseMapper<HookTaskDeviceConfig> {
    @Insert({
            "<script>",
            "INSERT INTO hook_task_device_config (device_id, task_id, create_by, status, create_time)",
            "SELECT DISTINCT",
            "    device_id,",
            "    #{taskId},",
            "    #{createBy},",
            "    '0',",
            "    NOW()",
            "FROM uid_device",
            "WHERE uid = #{uid}",
            "  AND NOT EXISTS (",
            "      SELECT 1 ",
            "      FROM hook_task_device_config h ",
            "      WHERE h.device_id = uid_device.device_id ",
            "        AND h.task_id = #{taskId}",
            "  )",
            "</script>"
    })
    int batchInsertByUid(
            @Param("uid") String uid,
            @Param("taskId") Integer taskId,
            @Param("createBy") String createBy
    );

}

