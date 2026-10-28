package cn.cqxy.newec.config;

import com.obs.services.ObsClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/25 15:35
 * @description: TODO
 */
@Configuration
public class ObsConfig {

    @Value("${hwyun.obs.endpoint}")
    private String HWYUN_OBS_ENDPOINT;
    @Value("${hwyun.obs.accessKeyId}")
    private String HWYUN_OBS_ACCESSKEYID;
    @Value("${hwyun.obs.accessKeySecret}")
    private String HWYUN_OBS_ACCESSKEYSECRET;

    @Bean
    public ObsClient getObsClient() {
        return new ObsClient(HWYUN_OBS_ACCESSKEYID, HWYUN_OBS_ACCESSKEYSECRET, HWYUN_OBS_ENDPOINT);
    }
}
