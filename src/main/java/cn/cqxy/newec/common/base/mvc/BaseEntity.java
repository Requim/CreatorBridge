package cn.cqxy.newec.common.base.mvc;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.util.Date;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/22 19:00
 * @description: TODO
 */
@Data
public class BaseEntity {
    /**
     * 主键ID
     */
    @TableId(value = "id",type = IdType.AUTO)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @TableField("created_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createdTime;
    @TableField("updated_time")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updatedTime;
    /**
     * 创建人ID
     */

    @JsonSerialize(using = ToStringSerializer.class)
    @TableField(value = "created_id",fill = FieldFill.INSERT)
    private Long createdId;
    /**
     * 更新人ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField(value = "updated_id",fill = FieldFill.UPDATE)
    private Long updatedId;
}
