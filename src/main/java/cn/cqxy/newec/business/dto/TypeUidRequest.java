package cn.cqxy.newec.business.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class TypeUidRequest {
    @NotBlank
    @Size(max = 15, message = "accountType 长度不能超过15")
    private String account_type;

    @NotNull(message = "page 不能为空")
    @Min(value = 1, message = "page 必须大于等于1")
    private Integer page;

    @NotNull(message = "limit 不能为空")
    @Min(value = 1, message = "limit 必须大于等于1")
    @Max(value = 1000, message = "limit 不能超过1000")
    private Integer limit;
}
