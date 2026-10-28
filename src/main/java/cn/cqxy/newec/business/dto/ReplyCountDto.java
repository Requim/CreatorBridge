package cn.cqxy.newec.business.dto;

public class ReplyCountDto {
    private Integer scriptAtid;  // 对应 act.link_script_id
    private Long replyCount;     // COUNT 结果

    // Getters and Setters
    public Integer getScriptAtid() { return scriptAtid; }
    public void setScriptAtid(Integer scriptAtid) { this.scriptAtid = scriptAtid; }
    public Long getReplyCount() { return replyCount; }
    public void setReplyCount(Long replyCount) { this.replyCount = replyCount; }
}
