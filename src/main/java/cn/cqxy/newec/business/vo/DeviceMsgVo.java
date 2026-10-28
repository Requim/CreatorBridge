package cn.cqxy.newec.business.vo;

import cn.cqxy.newec.business.entity.DeviceMsgSync;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.Date;

public class DeviceMsgVo extends DeviceMsgSync {

    // 隐藏父类中的字段（即使它在父类中）
    @JsonIgnore
    @Override
    public String getMsgToDevice() {
        return super.getMsgToDevice();
    }

    @JsonIgnore
    @Override
    public void setMsgToDevice(String notUse) {
        super.setMsgToDevice(notUse);
    }

    // 隐藏父类中的字段
    @JsonIgnore
    @Override
    public Date getToDeviceUpTime() {
        return super.getToDeviceUpTime();
    }

    @JsonIgnore
    @Override
    public void setToDeviceUpTime(Date bandDrfwId) {
        super.setToDeviceUpTime(bandDrfwId);
    }

    // 隐藏父类中的字段
    @JsonIgnore
    @Override
    public Integer getToFrotendIsRead() {
        return super.getToFrotendIsRead();
    }

    @JsonIgnore
    @Override
    public void setToFrotendIsRead(Integer bandDrfwId) {
        super.setToFrotendIsRead(bandDrfwId);
    }
}
