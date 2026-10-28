package cn.cqxy.newec.task.QueueTask;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/9 15:44
 * @description: TODO
 */
public class TaskType {

    /**
     * 标书段落分类类型
     */
    public enum TaskTypeEnum {
        PublicContentTask( "publicContentTask","内容发布"),
        LoginStateTask( "loginStateTask","登录状态变更"),
        CheckinSendContentTask( "checkinSendContentTask","校验发送内容是否成功");

        private String code = "";
        private String description = "";

        TaskTypeEnum(String code, String description) {
            this.code = code;
            this.description = description;
        }
        public String getDescription() {
            return description;
        }
        public String getCode() {
            return code;
        }
    }
}
