package cn.cqxy.newec.business.vo;

import cn.cqxy.newec.business.entity.EcHkMsgThree;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.Setter;

public class EcHkMsgThreeVo extends EcHkMsgThree {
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
}
