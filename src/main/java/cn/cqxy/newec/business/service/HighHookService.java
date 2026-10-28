package cn.cqxy.newec.business.service;

import cn.cqxy.newec.business.dto.HookTaskDto;
import cn.cqxy.newec.business.dto.InsertHookTaskRequest;
import cn.cqxy.newec.common.base.response.R;

import java.util.List;

public interface HighHookService {
    R<Object> listTasks();
    R<Object> get_statistics();
    R<Object> deleteTask(int taskId);
    R<Object> insertHookTask(InsertHookTaskRequest request);
    R<Object> updateHookTask(InsertHookTaskRequest request);
    List<HookTaskDto> getTaskTime(String uid,String deviceId);
    R<Object> getAllVideo(int taskId, int page, int pageSize);
    R<Object> changeTaskStatus(int status, int task_id);
    R<Object> changeChatScript(int id, List<?> script);
}
