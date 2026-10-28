package cn.cqxy.newec.business.mapper;

import cn.cqxy.newec.business.dto.HookTaskDto;
import cn.cqxy.newec.business.dto.InsertHookTaskRequest;
import cn.cqxy.newec.handler.MybatisMapTypeHandler;
import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

@Mapper
public interface HighHookMapper {
    @Select("""
    SELECT
        id AS task_id,
        task_type,
        task_object,
        task_name,
        task_parameters,
        belong_uid,
        secondary_reply_count,
        daily_grass_count,
        is_status AS status,
        douyin_id,
        douyin_name,
        time_range
    FROM hook_task_configuration
    WHERE belong_uid = #{belongUid}
    """)
    List<Map<String, Object>> listTasks(@Param("belongUid") String belongUid);

    @Select("""
    SELECT
        belong_uid
    FROM hook_task_configuration
    WHERE belong_uid = #{belongUid}
    LIMIT 1
    """)
    List<Map<String, Object>> listTask(@Param("belongUid") String belongUid);

    @Insert("""
INSERT INTO hook_task_configuration
(owner_id, task_type, task_parameters, task_object, create_time, task_name, belong_uid, time_range, douyin_id, douyin_name, daily_grass_count, secondary_reply_count)
VALUES (#{request.ownerId},#{request.taskType}, #{task_parameters}, #{request.taskObject}, #{request.createTime}, #{request.taskName}, #{request.belongUid}, #{time_range}, #{request.douyinId}, #{request.douyinName}, #{request.dailyGrassCount}, #{request.secondaryReplyCount})
""")
    @Options(useGeneratedKeys = true, keyProperty = "request.taskId", keyColumn = "id")
    int insertTask(@Param("request") InsertHookTaskRequest request, @Param("task_parameters") String task_parameters,@Param("time_range") String time_range);

    @Delete("""
    DELETE FROM hook_task_configuration
    WHERE id = #{taskId}
    """)
    int deleteTask(@Param("taskId") int taskId);

    @Select("""
    <script>
    SELECT
        id AS task_id,
        task_name,
        daily_grass_count,
        secondary_reply_count,
        task_type,
        task_object,
        task_parameters,
        time_range,
        douyin_id,
        douyin_name
    FROM hook_task_configuration t
    WHERE belong_uid = #{belongUid}
    AND is_status = 1 
      <if test='deviceId != null and deviceId != "" '>
     AND EXISTS (
            SELECT 1 
            FROM hook_task_device_config b 
            WHERE b.status = '0' 
              AND b.device_id =  #{deviceId}
              AND b.task_id = t.id
        )
     </if> 
     ORDER BY create_time DESC
                LIMIT 1
     </script>
    """)
    @Results({
            @Result(property = "task_id", column = "task_id"),
            @Result(property = "task_name", column = "task_name"),
            @Result(property = "daily_grass_count", column = "daily_grass_count"),
            @Result(property = "secondary_reply_count", column = "secondary_reply_count"),
            @Result(property = "task_type", column = "task_type"),
            @Result(property = "task_object", column = "task_object"),
            @Result(property = "task_parameters", column = "task_parameters", typeHandler = MybatisMapTypeHandler.class), // 👈 关键
            @Result(property = "time_range", column = "time_range"),
            @Result(property = "douyin_id", column = "douyin_id"),
            @Result(property = "douyin_name", column = "douyin_name")
    })
    List<HookTaskDto> getTaskTime(@Param("belongUid") String belongUid, @Param("deviceId") String deviceId);

    @Update("""
    UPDATE hook_task_configuration
    SET task_type = #{request.taskType},
    task_parameters = #{task_parameters},
    task_object = #{request.taskObject},
    task_name = #{request.taskName},
    time_range = #{time_range},
    douyin_id = #{request.douyinId},
    douyin_name = #{request.douyinName},
    secondary_reply_count = #{request.secondaryReplyCount},
    daily_grass_count = #{request.dailyGrassCount}
    WHERE owner_id = #{request.ownerId}
    AND id = #{request.taskId}
    """)
    int updateTask(@Param("request") InsertHookTaskRequest request, @Param("task_parameters") String task_parameters,@Param("time_range") String time_range);

    @Select("""
    SELECT
        id,belong_uid,comment_info,video_url,video_title,executed_count,reply_content,account_ids,updated_at,comment_num
    FROM comments_duoji
    WHERE task_id = #{taskId}
    AND belong_uid = #{uid}
    
    LIMIT #{limit}
    OFFSET #{offset}
    """)
    List<Map<String, Object>> getAllVideo(@Param("taskId") int taskId, @Param("uid") String uid, @Param("offset")int offset, @Param("limit") int limit,@Param("byDate") String byDate);

    @Select("""
        SELECT COUNT(*)
        FROM comments_duoji
        WHERE task_id = #{taskId}
        AND belong_uid = #{uid}
        """)
    int countAllVideo(@Param("taskId") int taskId, @Param("uid") String uid);

    @Select({
            "<script>",
            "SELECT",
            "    belong_uid,account_name,belong_device_id,account_type,account_id", // 必须加account_id！分组逻辑依赖
            "FROM ai_account_record",
            "WHERE account_id IN",
            " <foreach collection='account_ids' item='id' open='(' separator=',' close=')'>",
            "   #{id}",
            " </foreach>",
            "</script>"})
    List<Map<String, Object>> getAccount(@Param("account_ids") List<String> account_ids);

    @Update("""
    UPDATE hook_task_configuration
    SET is_status = #{status}
    WHERE id = #{task_id}
    AND belong_uid = #{uid}
    """)
    int changeTaskStatus(@Param("status") int status,@Param("task_id") int task_id,@Param("uid") String uid);

    @Select("""
    SELECT
        COUNT(DISTINCT account_id)
    FROM uid_app_account_send_record
    WHERE account_state = '正常'
    AND belong_uid = #{uid}
    AND run_date = #{byDate}
    """)
    int getOnlineAccountCount(@Param("uid") String uid, @Param("byDate") String byDate);

    @Select("""
    SELECT
        COUNT(*)
    FROM comments_duoji
    WHERE executed_count != 0
    AND belong_uid = #{uid}
    AND created_at >= #{byDate}
    """)
    int getCompleteCount(@Param("uid") String uid, @Param("byDate") String byDate);

    @Select("""
 
            SELECT 
      SUM(
          CASE 
              -- 如果没数据 (NULL)，视为离线 (1)，不计入在线统计
              WHEN d.to_frotend_up_time IS NULL THEN 0 
  
              -- 如果时间差 <= 60秒 (即 >60 为假/0)，视为在线 (1)，计入统计
              -- 原逻辑：>60 是 status。我们要统计 status=0，即 <=60
              WHEN TIMESTAMPDIFF(SECOND, d.to_frotend_up_time, NOW()) <= 60 THEN 1 
  
              -- 其他情况 (离线)，不计入
              ELSE 0 
          END
      ) AS online_count
  FROM uid_device t
  LEFT JOIN device_msg_sync d ON t.device_id = d.device_id
            where uid=#{uid}
    """)
    Integer getDeviceCount(@Param("uid") String uid);

    @Update("""
    UPDATE comments_duoji
    SET reply_content = #{script}
    WHERE id = #{id}
    """)
    int changeChatScript(@Param("id") int id,@Param("script") String script);
}
