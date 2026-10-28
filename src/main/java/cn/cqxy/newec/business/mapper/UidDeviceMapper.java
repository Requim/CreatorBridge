package cn.cqxy.newec.business.mapper;

import cn.cqxy.newec.business.dto.KeyWordTaskSummary;
import cn.cqxy.newec.business.dto.ReplyCountDto;
import cn.cqxy.newec.business.entity.EcHkMsgThree;
import cn.cqxy.newec.business.vo.DeviceMsgVo;
import cn.cqxy.newec.business.entity.ChatScriptLibrary;
import cn.cqxy.newec.business.entity.UidAppAccountSendRecord;
import cn.cqxy.newec.business.entity.UidDevice;
import cn.cqxy.newec.business.vo.UidDeviceVo;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;

import java.util.Date;
import java.util.List;

@Mapper
public interface UidDeviceMapper extends BaseMapper<UidDevice> {

    /**
     * 查询所有唯一的 UidDevice，按 uid 降序排列
     *
     * @return 所有去重后的设备列表
     */
    @Select("""
        SELECT DISTINCT 
            device_id,
            uid,
            device_information,
            device_expiration_time,
            device_name,
            device_os_version,
            device_biaoshi,
            device_task,
            device_bind_time
        FROM uid_device
        ORDER BY uid DESC
        """)
    List<UidDevice> selectAllDevice();

    /**
     * 根据 uid 查询设备（去重，按 uid 降序）
     *
     * @param uid 设备所属账号（非空）
     * @return 匹配的设备列表（通常 0 或 1 条，但保留 List 以防多条）
     */
    @Select("""
        SELECT DISTINCT 
            device_id,
            uid,
            device_information,
            device_expiration_time,
            device_name,
            device_code,
            device_os_version,
            device_biaoshi,
            device_task,
            device_bind_time
        FROM uid_device
        WHERE uid = #{uid}
        ORDER BY uid DESC
        """)
    List<UidDevice> selectDeviceByUid(@Param("uid") String uid);

    @Select("""
    <script>
    SELECT 
        t.device_id,
        t.uid,
        t.device_information,
        t.device_expiration_time,
        t.device_name,
        t.device_os_version,
        t.device_biaoshi,
        t.device_task,
        t.device_code,
        t.device_bind_time 
    FROM uid_device t 
    <where> 1=1 
        and uid=#{uid}
       </where> 
    ORDER BY uid DESC
    </script>
    """)
    Page<UidDevice> selectPageUidDevicePage(Page<UidDevice> page,
                                                            @Param("uid") String uid
    );

    @Select("""
    <script>
    SELECT 
        t.device_id,
        t.uid,
        t.device_information,
        t.device_expiration_time,
        t.device_name,
        t.device_os_version,
        t.device_biaoshi,
        t.device_code,
        t.device_bind_time,
        COALESCE(htdc.status, '1') AS hook_status,
         d.msg_to_frontend,
        				CASE 
                WHEN d.to_frotend_up_time IS NULL THEN 1\s
                ELSE TIMESTAMPDIFF(SECOND, d.to_frotend_up_time, NOW()) > 60\s
            END AS device_status
    FROM uid_device t 
        		left join device_msg_sync d on t.device_id=d.device_id
        left join (select task_id,device_id,status from hook_task_device_config where task_id=#{taskId} ) htdc on htdc.device_id=t.device_id
    <where> 1=1 
        and uid=#{uid}
       </where> 
    ORDER BY uid DESC
    </script>
    """)
    Page<UidDeviceVo> selectPageHookTaskConfigUidDevicePage(Page<UidDeviceVo> page,
                                                            @Param("taskId") String taskId,
                                                            @Param("uid") String uid
    );

    /**
     * 根据 run_date 查询账号记录（去重）
     *
     * @param runDate 指定的运行日期（非空）
     * @return 匹配的账号记录列表
     */
    @Select("""
        SELECT DISTINCT
            id,
            account_id,
            account_name,
            belong_uid,
            account_type,
            belong_device_id,
            account_state,
            account_information,
            send_count,
            send_failed_count,
            send_pinfan_count,
            run_date,
            pinfan_time,
            search_pinfan_time,
            shangxian_time
        FROM uid_app_account_send_record
        WHERE run_date = #{runDate}
        """)
    List<UidAppAccountSendRecord> selectUidAppAccountSendRecordByRunDate(@Param("runDate") Date runDate);

    /**
     * 根据 run_date 查询账号记录（去重）
     *
     * @param runDate 指定的运行日期（非空）
     * @return 匹配的账号记录列表
     */
    @Select("""
        SELECT DISTINCT
            id,
            account_id,
            account_name,
            belong_uid,
            account_type,
            belong_device_id,
            account_state,
            account_information,
            send_count,
            send_failed_count,
            send_pinfan_count,
            run_date,
            pinfan_time,
            search_pinfan_time,
            shangxian_time
        FROM uid_app_account_send_record
        WHERE run_date = #{runDate}
        AND belong_uid = #{uid}
        """)
    List<UidAppAccountSendRecord> selectUidAppAccountSendRecordByUid(@Param("runDate") Date runDate, @Param("uid") String uid);

    @Select("""
          <script>
        SELECT 
            account_id,
            account_name

        FROM uid_app_account_send_record
        <where>  1=1  
             <if test='accountType != null and accountType!= "" '>
              AND account_type = #{accountType} 
             </if>
        AND belong_device_id = #{deviceId}
             AND belong_uid = #{uid}
             and run_date= CURDATE()
            </where>
        GROUP BY account_id 
        </script>
        """)
    List<UidAppAccountSendRecord> selectUidAppAccountSendRecordByDeviceId( @Param("uid") String uid,@Param("deviceId") String deviceId, @Param("accountType") String accountType);


    /**
     * 分页查询未删除的聊天脚本（用于 look_chat_script_library）
     */
    @Select("""
    SELECT 
        script_atid,
        belong_uid,
        account_type,
        create_time,
        up_man,
        get_count,
        is_delete,
        chat_script
    FROM chat_script_library
    WHERE belong_uid = #{belongUid}
      AND account_type = #{accountType}
      AND is_delete = 0
    ORDER BY create_time DESC
    LIMIT #{limit} OFFSET #{offset}
    """)
    List<ChatScriptLibrary> selectPageByCondition(
            @Param("belongUid") String belongUid,
            @Param("accountType") String accountType,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("""
    SELECT
        script_atid,
        uid as belong_uid,
        account_type,
        create_time,
        get_count,
        is_delete,
        part1,
        part2,
        part3
    FROM ec_hk_msg_three
    WHERE uid = #{belongUid}
      AND account_type = #{accountType}
      AND is_delete = 0
    ORDER BY create_time DESC
    LIMIT #{limit} OFFSET #{offset}
    """)
    List<EcHkMsgThree> selectPageByConditionThree(
            @Param("belongUid") String belongUid,
            @Param("accountType") String accountType,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    /**
     * 查询符合条件的脚本总数（用于分页 total）
     */
    @Select("""
    SELECT COUNT(*)
    FROM chat_script_library
    WHERE belong_uid = #{belongUid}
      AND account_type = #{accountType}
      AND is_delete = 0
    """)
    long countByCondition(
            @Param("belongUid") String belongUid,
            @Param("accountType") String accountType
    );

    @Select("""
    SELECT COUNT(*)
    FROM ec_hk_msg_three
    WHERE uid = #{belongUid}
      AND account_type = #{accountType}
      AND is_delete = 0
    """)
    long countByConditionThree(
            @Param("belongUid") String belongUid,
            @Param("accountType") String accountType
    );

    @Select("""
    SELECT
        script_atid,
        uid as belong_uid,
        account_type,
        create_time,
        get_count,
        is_delete,
        part1,
        part2,
        part3
    FROM ec_hk_msg_three
    WHERE uid = #{belongUid}
      AND account_type = #{accountType}
      AND is_delete = 0
    ORDER BY RAND()
    LIMIT 1
    """)
    EcHkMsgThree selectChatThree(
            @Param("belongUid") String belongUid,
            @Param("accountType") String accountType
    );

    @Select("""
    SELECT 
        script_atid,
        belong_uid,
        account_type,
        create_time,
        up_man,
        get_count,
        is_delete,
        chat_script
    FROM chat_script_library
    WHERE belong_uid = #{belongUid}
      AND account_type = #{accountType}
      AND is_delete = 0
    ORDER BY RAND()
    LIMIT 1
    """)
    ChatScriptLibrary selectChatOne(
            @Param("belongUid") String belongUid,
            @Param("accountType") String accountType
    );
    /**
     * 批量查询每个 script_atid 的回复人数（关联 app_chat_task + uid_record_follow_customer）
     */
    @Select({
            "<script>",
            "SELECT",
            "  act.link_script_id AS script_atid,",
            "  COUNT(DISTINCT urfc.follow_customer_id) AS reply_count",
            "FROM app_chat_task act",
            "JOIN uid_record_follow_customer urfc ON urfc.follow_customer_id = act.send_customer_id",
            "WHERE urfc.belong_uid = #{belongUid}",
            "  AND urfc.follow_type IN (",
            "    'AI 自动回复',",
            "    'AI 自动回复-结束对话',",
            "    '消息列表私信',",
            "    '人工回复私信'",
            "  )",
            "  AND act.link_script_id IN",
            "  <foreach collection='scriptAtids' item='id' open='(' separator=',' close=')'>",
            "    #{id}",
            "  </foreach>",
            "GROUP BY act.link_script_id",
            "</script>"
    })
    List<ReplyCountDto> selectReplyCounts(
            @Param("belongUid") String belongUid,
            @Param("scriptAtids") List<Integer> scriptAtids
    );

    @Select("""
    SELECT 
        katid,
        belong_uid,
        account_type,
        who_get_account_id,
        who_get_device_id,
        get_time,
        create_time,
        state,
        key_word,
        is_fenpei,
        key_word_class,
        fp2,
        fp3,
        fp4,
        fp5,
        st2,
        st3,
        st4,
        st5,
        gtcid2,
        gtcid3,
        gtcid4,
        gtcid5,
        gtm2,
        gtm3,
        gtm4,
        gtm5
    FROM key_word_task
    WHERE belong_uid = #{belongUid}
      AND account_type = #{accountType}
    ORDER BY create_time DESC
    LIMIT #{limit} OFFSET #{offset}
    """)
    List<KeyWordTaskSummary> selectKeyWordTask(
            @Param("belongUid") String belongUid,
            @Param("accountType") String accountType,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    @Select("""
    SELECT COUNT(*)
    FROM key_word_task
    WHERE belong_uid = #{belongUid}
      AND account_type = #{accountType}
    """)
    int countKeyWordTask(
            @Param("belongUid") String belongUid,
            @Param("accountType") String accountType
    );

    /**
     * 查询指定设备ID列表的前端消息（只查4个字段）
     */
    @Select({
            "<script>",
            "SELECT device_id, msg_to_frontend, to_frotend_up_time, to_device_is_read",
            "FROM device_msg_sync",
            "WHERE device_id IN",
            "<foreach collection='deviceIds' item='id' open='(' separator=',' close=')'>",
            "#{id}",
            "</foreach>",
            "</script>"
    })
    List<DeviceMsgVo> selectFrontendMsgByDeviceIds(@Param("deviceIds") List<String> deviceIds);

    /**
     * 批量更新 to_frotend_is_read = 1
     */
    @Update({
            "<script>",
            "UPDATE device_msg_sync",
            "SET to_frotend_is_read = 1",
            "WHERE device_id IN",
            "<foreach collection='deviceIds' item='id' open='(' separator=',' close=')'>",
            "#{id}",
            "</foreach>",
            "</script>"
    })
    int updateToFrontendIsRead(@Param("deviceIds") List<String> deviceIds);

    @Update("""
    UPDATE uid_device
    SET device_task = #{deviceTask}
    WHERE device_id = #{deviceId}
    """)
    int updateDeviceTask(
            @Param("deviceId") String deviceId,
            @Param("deviceTask") String deviceTask
    );

    @Update("""
    UPDATE uid_device
    SET device_task = #{deviceTask}
    WHERE uid = #{uid}
    """)
    int updateAllDeviceTask(
            @Param("uid") String uid,
            @Param("deviceTask") String deviceTask
    );

    @Insert("""
    INSERT INTO chat_script_library
    (belong_uid, account_type, chat_script, up_man)
    VALUES (#{belong_uid},#{account_type}, #{chat_script}, #{up_man})
    """)
    int insertScriptLibrary(@Param("belong_uid") String belong_uid, @Param("account_type") String account_type, @Param("chat_script") String chat_script, @Param("up_man") String up_man);

    @Insert("""
    INSERT INTO ec_hk_msg_three
    (script_atid, uid, account_type, part1, part2,part3)
    VALUES (#{id},#{belong_uid},#{account_type}, #{part1}, #{part2}, #{part3})
    """)
    int insertScriptLibraryThree(@Param("id") String id,@Param("belong_uid") String belong_uid, @Param("account_type") String account_type, @Param("part1") String part1, @Param("part2") String part2, @Param("part3") String part3);

    @Select("""
    SELECT COUNT(1)
    FROM chat_script_library
    WHERE belong_uid = #{belong_uid}
      AND account_type = #{account_type}
      AND chat_script = #{chat_script}
      AND is_delete = 0
    """)
    int checkScriptExists(
            @Param("belong_uid") String belong_uid,
            @Param("account_type") String account_type,
            @Param("chat_script") String chat_script
    );


    @Update("""
    UPDATE chat_script_library
    SET is_delete = 1
    WHERE script_atid = #{scriptAtId}
""")
    int deleteScript(@Param("scriptAtid") int scriptAtid);

    @Update("""
    UPDATE ec_hk_msg_three
    SET is_delete = 1
    WHERE script_atid = #{scriptAtId}
""")
    int deleteScriptThree(@Param("scriptAtid") String scriptAtid);

    @Insert("""
    INSERT INTO key_word_task
    (belong_uid, account_type, key_word)
    VALUES (#{belong_uid},#{account_type}, #{key_word})
    """)
    int insertKeyWordTask(@Param("belong_uid") String belong_uid, @Param("account_type") String account_type, @Param("key_word") String key_word);

    @Select("""
    SELECT COUNT(1)
    FROM key_word_task
    WHERE belong_uid = #{belong_uid}
      AND account_type = #{account_type}
      AND key_word = #{key_word}
    """)
    int checkKeyWordExists(
            @Param("belong_uid") String belong_uid,
            @Param("account_type") String account_type,
            @Param("key_word") String key_word
    );
    @Delete("""
    DELETE FROM key_word_task
    WHERE katid = #{katid}
    """)
    int deleteKeyWord(@Param("katid") int katid);
}
