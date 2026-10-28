package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.entity.RichFileStor;
import cn.cqxy.newec.brand.mapper.RichFileStorMapper;
import cn.cqxy.newec.brand.service.RichFileStorService;

import cn.cqxy.newec.utils.SnowFlake;
import cn.hutool.core.util.StrUtil;
import com.obs.services.ObsClient;
import com.obs.services.model.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.text.DecimalFormat;
import java.util.*;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.util.Assert;
import org.springframework.web.multipart.MultipartFile;

/**
 * 富小易文件存储(RichFileStor)表服务实现类
 *
 * @author makejava
 * @since 2025-12-25 16:42:10
 */
@Service
public class RichFileStorServiceImpl extends ServiceImpl< RichFileStorMapper,RichFileStor>
    implements RichFileStorService {

    @Value("${hwyun.obs.uploadType:SYSTEM}")
    private String UPLOAD_TYPE;
    // 华为云OBS存储桶名称配置
    @Value("${hwyun.obs.bucketName}")
    private String HWYUN_OBS_BUCKETNAME;
    /**
     * 系统判断是否有网络
     */
    private static final String SYSTEM = "SYSTEM";
    /**
     * 指定华为OBS
     */
    private static final String HW_OBS = "HW_OBS";
    /**
     * 指定本地
     */
    private static final String LOCALHOST = "LOCALHOST";

    public static String FILE_SERVICE_HW_OBS = "HW_OBS";

    // 默认文件存储路径
    String defaultFilePaht = "/default";

    // 当前服务名称
    String serviceName = "mini-service";

    // AES加密密钥，用于文件授权访问
    public String aesKey = "4101d7bcfe86b6bf122a1ac3fb64d688";
    // 定义不允许的特殊字符
    private static final String SPECIAL_CHARS = "[\\\\/:*?\"<>|_+]";
    @Autowired
    private ObsClient obsClient;


    public Map<String, Object> uploadFileToObs(MultipartFile file, String obsDirPrefix) {
        Map dataMap = new HashMap();
        return getDataMap(file, obsDirPrefix, dataMap);
    }

    private Map getDataMap(MultipartFile file, String obsDirPrefix, Map dataMap) {
        try {
            RichFileStor fileStor = saveFile(file, obsDirPrefix);
            //dataMap.put("obsFilename", fileStor.getMd5());
            dataMap.put("fileName", fileStor.getFileName());
            dataMap.put("id", fileStor.getId().toString());
            dataMap.put("url", fileStor.getFileUrl());

            return dataMap;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }


    public RichFileStor saveFile(MultipartFile file, String dirPrefix) throws IOException {
        // 文件为空校验
        if (file == null || file.getSize() == 0) {
            Assert.isTrue(false, "文件不能为空");
        }
        // 获取原始文件名并调用带权限参数的保存方法
        String originalFilename = file.getOriginalFilename();
        // 处理文件名
        String fileName = StrUtil.trim(originalFilename);
        // 获取文件大小
        long size = file.getSize();
        String sizeStr = fileSizeToStr(size);
        String filePath = "";

        // 构建文件存储路径
        if (StrUtil.isEmpty(dirPrefix)) {
            dirPrefix = serviceName + defaultFilePaht;
        } else {
            dirPrefix = serviceName + "/" + dirPrefix;
        }
        if (!dirPrefix.endsWith("/")) {
            dirPrefix = dirPrefix + "/";
        }

        // 创建文件存储对象
        RichFileStor fileStor = new RichFileStor();
        fileStor.setId(SnowFlake.nextId());
        fileStor.setFileName(fileName);
        fileStor.setFileSize(sizeStr);
        fileStor.setFileSizeNum(size);
        fileStor.setCreatedTime(new Date());
        fileStor.setUpdatedTime(new Date());

        filePath = dirPrefix + fileStor.getId() + "/" + fileName;
        fileStor.setFilePath(filePath);
        // 华为云
        fileStor.setFileServer(FILE_SERVICE_HW_OBS);
        InputStream is = file.getInputStream();

//        String contentType = getContentType(fileName);
//        // 设置元数据
//        ObjectMetadata metadata = new ObjectMetadata();
//        metadata.setContentType(contentType);
//
//        PutObjectRequest request = new PutObjectRequest(HWYUN_OBS_BUCKETNAME,filePath, is);
//        request.setMetadata(metadata);
//        PutObjectResult responseResult = obsClient.putObject(request);

        PutObjectResult responseResult = obsClient.putObject(HWYUN_OBS_BUCKETNAME, filePath, is);

        is.close();
        if (responseResult.getStatusCode() == 200) {

            String url = URLDecoder.decode(responseResult.getObjectUrl(), "UTF-8");
            fileStor.setFileUrl(url);

        } else {
            Assert.isTrue(false, "文件上传失败,请稍后再试!");
        }

        save(fileStor);
        return fileStor;
    }


    @Override
    public boolean removeById(Long id) {
        RichFileStor fileStor = getById(id);
        if (fileStor == null) {
            return false;
        }
        String filePath = fileStor.getFilePath();
        if (StrUtil.isBlank(filePath)) {
            return false;
        }
        obsClient.deleteObject(HWYUN_OBS_BUCKETNAME, filePath);
        return super.removeById(id);
    }

    public static String fileSizeToStr(long size) {
        double sizeMb = (double) size / 1048576.0D;
        if (sizeMb >= 1.0D) {
            DecimalFormat df = new DecimalFormat("0.00");
            String sizeStr = df.format((double) size / 1048576.0D) + "MB";
            return sizeStr;
        } else {
            double sizeKb = (double) size / 1024.0D;
            if (sizeKb > 0.0D) {
                String sizeStr = size / 1024L + "KB";
                return sizeStr;
            } else {
                return size + "B";
            }
        }
    }

    private String getRandomName(String originalFileName) {
        // 获取文件扩展名
        String subString = originalFileName.substring(originalFileName.lastIndexOf(".")).toLowerCase();
        // 获取文件名（不含扩展名）
        String simpleName = Objects.requireNonNull(originalFileName).substring(0,
                Objects.requireNonNull(originalFileName).lastIndexOf("."));
        // 返回时间戳_文件名.扩展名 格式
        return System.currentTimeMillis() + "_" + simpleName + subString;
    }

    // 工具方法：根据扩展名返回 MIME 类型
    private String getContentType(String filename) {
        if (filename == null) return "application/octet-stream";

        String ext = filename.substring(filename.lastIndexOf(".") + 1).toLowerCase();
        switch (ext) {
            case "png":
                return "image/png";
            case "jpg":
            case "jpeg":
                return "image/jpeg";
            case "gif":
                return "image/gif";
            case "webp":
                return "image/webp";
            case "bmp":
                return "image/bmp";

            case "mp4":
                return "video/mp4";          // ✅ 最佳选择
            case "webm":
                return "video/webm";
            case "ogg":
            case "ogv":
                return "video/ogg";
            case "mov":
                return "video/quicktime";    // Safari 支持较好
            default:
                return "application/octet-stream";
        }
    }



}
