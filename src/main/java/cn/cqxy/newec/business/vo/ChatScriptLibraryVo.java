package cn.cqxy.newec.business.vo;

import cn.cqxy.newec.business.entity.ChatScriptLibrary;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.Setter;


public class ChatScriptLibraryVo extends ChatScriptLibrary {
    @Getter
    @Setter
    private Long replyCount;    // 新增：回复人数
    @Getter
    @Setter
    private String replyRate;   // 新增：回复率（格式化字符串）

    // 隐藏父类中的 notUse 字段（即使它在父类中）
    @JsonIgnore
    @Override
    public Integer getNotUse() {
        return super.getNotUse();
    }

    @JsonIgnore
    @Override
    public void setNotUse(Integer notUse) {
        super.setNotUse(notUse);
    }

    // 隐藏父类中的 bandDrfwId 字段
    @JsonIgnore
    @Override
    public Integer getBandDrfwId() {
        return super.getBandDrfwId();
    }

    @JsonIgnore
    @Override
    public void setBandDrfwId(Integer bandDrfwId) {
        super.setBandDrfwId(bandDrfwId);
    }
}
