package cn.cqxy.newec.business.dto;

import lombok.Data;

import java.util.Date;

@Data
public class KeyWordTaskSummary {
    private String katid;
    private String belongUid;
    private String accountType;
    private String whoGetAccountId;
    private String whoGetDeviceId;
    private Date getTime;
    private Date createTime;
    private Integer state;
    private String keyWord;
    private Boolean isFenpei;
    private String keyWordClass;
    private String fp2, fp3, fp4, fp5;
    private String st2, st3, st4, st5;
    private String gtcid2, gtcid3, gtcid4, gtcid5;
    private Date gtm2, gtm3, gtm4, gtm5;

}
