package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.entity.RichBrandContentPublic;
import cn.cqxy.newec.brand.entity.RichBrandContentPublicDetails;
import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.mapper.RichBrandContentPublicMapper;
import cn.cqxy.newec.brand.service.PublicContentService;
import cn.cqxy.newec.brand.service.PlatformTypeBaseService;
import cn.cqxy.newec.brand.service.RichBrandAccountService;
import cn.cqxy.newec.brand.service.RichBrandContentPublicDetailsService;
import cn.cqxy.newec.task.QueueTask.TaskQueueManager;
import cn.cqxy.newec.task.QueueTask.TaskType;
import cn.cqxy.newec.utils.BrandUtils;
import cn.cqxy.newec.utils.SecurityUtil;
import cn.cqxy.newec.utils.SnowFlake;
import cn.cqxy.newec.brand.vo.RichBrandContentPublicDetailsVo;
import cn.cqxy.newec.brand.vo.RichBrandContentPublicVo;
import cn.cqxy.newec.common.PublicEnums;
import cn.cqxy.newec.common.base.response.R;
import cn.cqxy.newec.config.PublicMoreApiConfig;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.CollectionUtils;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.stream.Collectors;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/30 10:56
 * @description: TODO
 */
@Slf4j
@Service
public class PublicContentServiceImpl  extends BaseServiceImpl<RichBrandContentPublic, RichBrandContentPublicVo> implements PublicContentService {
    public PublicContentServiceImpl(RichBrandContentPublicMapper mapper) {
        super(mapper);
    }

    @Autowired
    private List<PlatformTypeBaseService> platformServices;
    @Autowired
    private  RichBrandAccountService richBrandAccountService;

    @Qualifier("topicTaskExecutor")
    @Autowired
    private  ExecutorService executor;

    @Autowired
    private TransactionTemplate transactionTemplate;
    @Autowired
    private TaskQueueManager taskQueueManager;
    @Autowired
    private RichBrandContentPublicDetailsService richBrandContentPublicDetailsService;

    @Override
    public R<Object>  publicImage(RichBrandContentPublic params) {
        log.info("图片发布开始:param:{}", JSONUtil.toJsonStr(params));
        LambdaUpdateWrapper<RichBrandContentPublic> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(RichBrandContentPublic::getBussId, params.getBussId());
        updateWrapper.set(RichBrandContentPublic::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNING.getCode()));
        update(updateWrapper);


        List<String> platformTypeList =JSONUtil.toList(params.getPlatformType(), String.class);
        //获取前端上传上来的所以话题
        List<HashMap> topicList = JSONUtil.toList(params.getTopic(), HashMap.class);
        List<String> images = JSONUtil.toList(params.getSendPath(), String.class);

        HashMap<String, Object> params1 = new HashMap<>();
        params1.put("bussId", params.getBussId());
        params1.put("platformType", platformTypeList);
        params1.put("topics", topicList);
        params1.put("images", images);
        params1.put("title", params.getTitle());
        params1.put("content", params.getContent());
        params1.put("publishTime", params.getSendTime());
        params1.put("createdId", params.getCreatedId());
        if (!StrUtil.isBlank(params.getSendTime()) && !params.getSendTime().equals("0")){
            BrandUtils.checkPublishTime( params.getSendTime());
        }

        List<File> imageFiles = new ArrayList<>();
        try {
            for (String image : images) {
                if (StrUtil.isBlank(image))
                    continue;
                try {
                    File imageFile = BrandUtils.downloadToTempFile(image);
                    imageFiles.add(imageFile);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }

            }
            if (imageFiles.isEmpty()) {
                log.warn("图片加载失败");
                updateWrapper.clear();
                updateWrapper.eq(RichBrandContentPublic::getBussId, params.getBussId());
                updateWrapper.set(RichBrandContentPublic::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
                updateWrapper.set(RichBrandContentPublic::getSubmitRes, "图片加载失败");
                update(updateWrapper);
                return R.fail("图片加载失败");
            }
            params1.put("imageFiles", imageFiles);


            List<String> errInfo = new ArrayList<>();
            for (String platformType : platformTypeList) {
                // 找到对应的平台服务
                Optional<PlatformTypeBaseService> serviceOpt = platformServices.stream()
                        .filter(service -> {
                            String simpleName = service.getPlatformType().getCode();
                            return platformType.equals(simpleName);
                        })
                        .findFirst();
                if (serviceOpt.isEmpty()) {
                    log.warn("未找到平台 {} 对应的服务实现，当前平台实现：{}", platformType,platformServices!=null?JSONUtil.toJsonStr(platformServices):"null");
                    continue;
                }
                try {
                    PlatformTypeBaseService service = serviceOpt.get();

                    List<HashMap<String, Object>> maps = service.publicImages(params1);
                    log.info("平台 {} 图片发布完成，结果：{}", platformType, JSONUtil.toJsonStr(maps));
                } catch (Exception e) {
                    log.error("平台 {} 图片发布失败：{}", platformType, e.getMessage(), e);
                    errInfo.add(platformType + ":" + e.getMessage());
                }
            }

            updateWrapper.clear();
            updateWrapper.eq(RichBrandContentPublic::getBussId, params.getBussId());
            updateWrapper.set(RichBrandContentPublic::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
            updateWrapper.set(RichBrandContentPublic::getSubmitRes, JSONUtil.toJsonStr(errInfo));
            update(updateWrapper);

            return R.ok();
        } catch (Exception e) {
            log.error("图片发布异常：{}", e.getMessage(), e);
            List<String> errInfo =new ArrayList<>();
            errInfo.add( e.getMessage());
            updateWrapper.clear();
            updateWrapper.eq(RichBrandContentPublic::getBussId, params.getBussId());
            updateWrapper.set(RichBrandContentPublic::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            updateWrapper.set(RichBrandContentPublic::getSubmitRes, JSONUtil.toJsonStr(errInfo));
            update(updateWrapper);
            return R.fail("图片发布失败");
        }finally {
            for (File imageFile : imageFiles) {
                if(imageFile!=null && imageFile.exists()) {
                    imageFile.delete();
                }
            }
        }
    }

    public R<Object> publicVideo(RichBrandContentPublic params) {

        log.info("视频发布开始:param:{}", JSONUtil.toJsonStr(params));
        LambdaUpdateWrapper<RichBrandContentPublic> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(RichBrandContentPublic::getBussId, params.getBussId());
        updateWrapper.set(RichBrandContentPublic::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNING.getCode()));
        update(updateWrapper);

        List<String> platformTypeList =JSONUtil.toList(params.getPlatformType(), String.class);
        //获取前端上传上来的所以话题
        List<HashMap> topicList = JSONUtil.toList(params.getTopic(), HashMap.class);
        String videoUrl =params.getSendPath();
        HashMap<String, Object> params1 = new HashMap<>();
        params1.put("bussId", params.getBussId());
        params1.put("platformType", platformTypeList);
        params1.put("topics", topicList);
        params1.put("videoUrl", videoUrl);
        params1.put("publishSource", params.getPublishSource());
        params1.put("geoTaskId", params.getGeoTaskId());
        params1.put("title", params.getTitle());
        params1.put("content", params.getContent());
        params1.put("publishTime", params.getSendTime());
        params1.put("createdId", params.getCreatedId());

        if (!StrUtil.isBlank(params.getSendTime()) && !params.getSendTime().equals("0")){
            BrandUtils.checkPublishTime( params.getSendTime());
        }
        if (params.getCreatedId() == null ) {
            return R.fail("缺少创建人id");
        }
        // 参数校验
        if (platformTypeList.isEmpty()) {
            return R.fail("缺少平台类型参数");
        }


        if (videoUrl.isEmpty()) {
            return R.fail("缺少视频参数");
        }


        File videoFile = null;

        List<File> coverFiles =new ArrayList<>();
        try {
            // 下载视频
//            videoFile = BrandUtils.downloadToTempFile(videoUrl);
//            params1.put("video", videoFile);

            // 生成封面
            //coverFile = BrandUtils.grabFrameToTempFile(videoFile.getAbsolutePath());

            List<String> videoUrlList =new ArrayList<>();

            if (StrUtil.isNotBlank(params.getPublishSource()) && params.getPublishSource().equals(PublicEnums.PublishSource.GEO.getCode())) {
                videoUrlList = Arrays.asList(videoUrl.split(","));
                log.info("GEO视频发布任务开始:param:{}", JSONUtil.toJsonStr(params));
                //获取每个平台的账号数，找出在线账号数最多的平台
                // List<HashMap<String, Object>> platformPublishAccountCount = richBrandAccountService.getPlatformPublishAccountCount(params.getCreatedId(), platformTypeList);
                //HashMap<String, Object> map = platformPublishAccountCount.stream().max(Comparator.comparingInt(o -> Integer.parseInt(o.get("accountCount").toString()))).get();
                //Long accountCount = (Long) map.get("accountCount");

                HashMap<String, Object> paramTmp = new HashMap<>();
                paramTmp.put("count", videoUrlList.size() - 1);
                paramTmp.put("taskId", params.getGeoTaskId());
                paramTmp.put("content", params.getContent());
                paramTmp.put("title", params.getTitle());
                List<HashMap<String, Object>> titleHashMaps = new ArrayList<>();
                if (videoUrlList.size() > 1) {
                    titleHashMaps = titleContentGeneratet(paramTmp);
                }
                HashMap<String, Object> videoMapItem = new HashMap<>();
                videoMapItem.put("title", params.getTitle());
                videoMapItem.put("content", params.getContent());
                titleHashMaps.addFirst(videoMapItem);

                for (int i = 0; i < titleHashMaps.size(); i++) {
                    HashMap<String, Object> videoMap = titleHashMaps.get(i);
                    videoMap.put("videoUrl", videoUrlList.get(i));
                    File coverFile = BrandUtils.grabFrameToTempFile(videoUrlList.get(i));
                    videoMap.put("cover", coverFile);
                    coverFiles.add(coverFile);
                }
                params1.put("videoAndTitleList", titleHashMaps);

            }else {
                log.info("普通--视频发布任务开始:param:{}", JSONUtil.toJsonStr(params));
                File  coverFile = BrandUtils.grabFrameToTempFile(videoUrl);
                params1.put("cover", coverFile);
                coverFiles.add(coverFile);
            }

            List<String> errInfo =new ArrayList<>();
            // 遍历平台发布视频


            for (String platformType : platformTypeList) {
                Optional<PlatformTypeBaseService> serviceOpt = platformServices.stream()
                        .filter(service -> platformType.equals(service.getPlatformType().getCode()))
                        .findFirst();

                if (serviceOpt.isEmpty()) {
                    log.warn("未找到平台 {} 对应的服务实现，当前平台实现：{}", platformType,platformServices!=null?JSONUtil.toJsonStr(platformServices):"null");
                    continue;
                }
                try {
                    // 发布视频
                    PlatformTypeBaseService service = serviceOpt.get();
                    List<HashMap<String, Object>> maps = service.publicVideo(params1);
                    log.info("平台 {} 视频发布完成，结果：{}", platformType, JSONUtil.toJsonStr(maps));
                } catch (Exception e) {
                    log.error("平台 {} 视频发布失败：{}", platformType, e.getMessage(), e);
                    errInfo.add(platformType + ":" + e.getMessage());
                    // TODO: 增加重试机制
                }
            }
            updateWrapper.clear();
            updateWrapper.eq(RichBrandContentPublic::getBussId, params.getBussId());
            updateWrapper.set(RichBrandContentPublic::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
            updateWrapper.set(RichBrandContentPublic::getSubmitRes, JSONUtil.toJsonStr(errInfo));
            update(updateWrapper);

            return R.ok();
        } catch (Exception e) {
            log.error("视频发布异常：{}", e.getMessage(), e);
            List<String> errInfo =new ArrayList<>();
            errInfo.add( e.getMessage());
            updateWrapper.clear();
            updateWrapper.eq(RichBrandContentPublic::getBussId, params.getBussId());
            updateWrapper.set(RichBrandContentPublic::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNERR.getCode()));
            updateWrapper.set(RichBrandContentPublic::getSubmitRes, JSONUtil.toJsonStr(errInfo));
            update(updateWrapper);

            return R.fail("视频发布失败");
        } finally {
            // 清理临时文件
            if (videoFile != null && videoFile.exists()) {
                videoFile.delete();
            }
            for (File coverFile : coverFiles){
                if (coverFile != null && coverFile.exists()) {
                    coverFile.delete();
                }
            }

        }
    }

    /**
     * 根据发布详情id 重发布图片
     * @param params
     * @return
     */
    public R<Object> publicImageByDetailId(HashMap<String, Object> params) {

        log.info("根据发布详情id 发送图片:param:{}", JSONUtil.toJsonStr(params));
        String detailId = params.get("detailId").toString();
        RichBrandContentPublicDetailsVo richBrandContentPublicDetails=null;
        RichBrandContentPublic richBrandContentPublic=null;

        if (params.containsKey("richBrandContentPublicDetails")) {
            richBrandContentPublicDetails=(RichBrandContentPublicDetailsVo) params.get("richBrandContentPublicDetails");
        }else {
            richBrandContentPublicDetails = richBrandContentPublicDetailsService.getInfoById(detailId);
        }
        if (richBrandContentPublicDetails == null) {
            return R.fail("发布详情不存在");
        }
        if(richBrandContentPublicDetails.getStatus().toString().equals(PublicEnums.PublishRunStatus.RUNING.getCode())){
            return R.fail("正在发布中");
        }
        LambdaUpdateWrapper<RichBrandContentPublicDetails> updateWrapperDetails = new LambdaUpdateWrapper<>();
        updateWrapperDetails.set(RichBrandContentPublicDetails::getStatus,Integer.parseInt(PublicEnums.PublishRunStatus.RUNING.getCode()));
        updateWrapperDetails.eq(RichBrandContentPublicDetails::getId,richBrandContentPublicDetails.getId());
        richBrandContentPublicDetailsService.update(updateWrapperDetails);

        if (params.containsKey("richBrandContentPublic")){
            richBrandContentPublic=(RichBrandContentPublic) params.get("richBrandContentPublic");
        }else {
            LambdaQueryWrapper<RichBrandContentPublic> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(RichBrandContentPublic::getBussId, richBrandContentPublicDetails.getBussId());
            queryWrapper.last("limit 1");
            richBrandContentPublic = getOne(queryWrapper);
        }
        if (richBrandContentPublic == null) {
            return R.fail("发布任务不存在");
        }

        RichBrandAccount richBrandAccount = new RichBrandAccount();
        richBrandAccount.setId(richBrandContentPublicDetails.getAccountId());
        richBrandAccount.setCookie(richBrandContentPublicDetails.getUserCookie());
        richBrandAccount.setUserId(richBrandContentPublicDetails.getUserId());
        richBrandAccount.setUserName(richBrandContentPublicDetails.getUserName());
        richBrandAccount.setPlatformType(richBrandContentPublicDetails.getPlatformType());

        String imges = StrUtil.isNotBlank(richBrandContentPublicDetails.getSendPath()) ? richBrandContentPublicDetails.getSendPath() : richBrandContentPublic.getSendPath();
        List<String> images = JSONUtil.toList(imges, String.class);
        //获取前端上传上来的所以话题
        List<HashMap> topicList = JSONUtil.toList(richBrandContentPublic.getTopic(), HashMap.class);
        String platformType = richBrandContentPublicDetails.getPlatformType();
        if (platformType.isEmpty()) {
            return R.fail("缺少平台参数");
        }
        //过滤掉非抖音话题
        List<HashMap> topics = topicList.stream().filter(
                topic -> topic.getOrDefault("platformType", "").toString().equals(platformType)).toList();

        if (!StrUtil.isBlank(richBrandContentPublic.getSendTime()) && !richBrandContentPublic.getSendTime().equals("0")) {
            BrandUtils.checkPublishTime(richBrandContentPublic.getSendTime());
        }

        if (images.isEmpty()) {
            return R.fail("缺少图片参数");
        }
        List<File> imageFiles = new ArrayList<>();
        try {

            for (String image : images) {
                if (StrUtil.isBlank(image))
                    continue;
                try {
                    File imageFile = BrandUtils.downloadToTempFile(image);
                    imageFiles.add(imageFile);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            LambdaUpdateWrapper<RichBrandContentPublic> updateWrapper = new LambdaUpdateWrapper<>();
            if (imageFiles.isEmpty()) {
                log.warn("图片加载失败");
                updateWrapper.clear();
                updateWrapper.eq(RichBrandContentPublic::getBussId, richBrandContentPublicDetails.getBussId());
                updateWrapper.set(RichBrandContentPublic::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
                updateWrapper.set(RichBrandContentPublic::getSubmitRes, "图片加载失败");
                update(updateWrapper);
                return R.fail("图片加载失败");
            }


            HashMap<String, Object> publicParam = new HashMap<>();
            publicParam.put("title", richBrandContentPublic.getTitle());
            publicParam.put("content", richBrandContentPublic.getContent());
            publicParam.put("imageFiles", imageFiles);
            publicParam.put("images", images);
            publicParam.put("publishTime", richBrandContentPublic.getSendTime());
            publicParam.put("richBrandAccount", richBrandAccount);
            publicParam.put("publishSource", richBrandContentPublic.getPublishSource());
            publicParam.put("geoTaskId", richBrandContentPublic.getGeoTaskId());
            publicParam.put("topics", topics);
            publicParam.put("bussId", richBrandContentPublic.getBussId());
            publicParam.put("publishType", richBrandContentPublic.getBussType());
            publicParam.put("createdId", richBrandContentPublic.getCreatedId());

            // 遍历平台发布视频
            Optional<PlatformTypeBaseService> serviceOpt = platformServices.stream()
                    .filter(service -> platformType.equals(service.getPlatformType().getCode()))
                    .findFirst();
            if (serviceOpt.isEmpty()) {
                log.info("未找到平台 {} 对应的服务实现，当前平台实现：{}", platformType, platformServices != null ? JSONUtil.toJsonStr(platformServices) : "null");
            }
            try {
                // 发布视频
                PlatformTypeBaseService service = serviceOpt.get();
                RichBrandContentPublicDetails res = service.publicImagesOneAccount(publicParam);

                log.info("平台 {} 图片发布完成，结果：{}", richBrandContentPublicDetails.getPlatformType(), JSONUtil.toJsonStr(res));
                richBrandContentPublicDetailsService.removeById(richBrandContentPublicDetails.getId());
                richBrandContentPublicDetailsService.save(res);
                if (!res.getStatus().toString().equals(PublicEnums.PublishRunStatus.RUNED.getCode())) {
                    return R.fail("图片发布失败",res);
                }
                updateWrapper.clear();
                updateWrapper.eq(RichBrandContentPublic::getBussId, richBrandContentPublicDetails.getBussId());
                updateWrapper.set(RichBrandContentPublic::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
                updateWrapper.set(RichBrandContentPublic::getSubmitRes, "");
                update(updateWrapper);
                return R.ok();
            } catch (Exception e) {
                log.error("平台 {} 图片发布失败：{}", platformType, e.getMessage(), e);
                return R.fail("图片发布失败");
            }
        } finally {
            for (File imageFile : imageFiles) {
                if (imageFile != null && imageFile.exists()) {
                    imageFile.delete();
                }
            }
        }


    }

    /**
     * 根据发布详情id 重发布视频
     *
     * @param params
     * @return
     */
    public R<Object> publicVideoByDetailId(HashMap<String, Object> params) {

        log.info("根据发布详情id 发布视频:param:{}", JSONUtil.toJsonStr(params));
        String detailId = params.get("detailId").toString();
        RichBrandContentPublicDetailsVo richBrandContentPublicDetails=null;
        RichBrandContentPublic richBrandContentPublic=null;
        if (params.containsKey("richBrandContentPublicDetails")) {
            richBrandContentPublicDetails=(RichBrandContentPublicDetailsVo) params.get("richBrandContentPublicDetails");
        }else {
            richBrandContentPublicDetails = richBrandContentPublicDetailsService.getInfoById(detailId);
        }
        if (richBrandContentPublicDetails == null) {
            return R.fail("发布详情不存在");
        }
        if(richBrandContentPublicDetails.getStatus().toString().equals(PublicEnums.PublishRunStatus.RUNING.getCode())){
            return R.fail("正在发布中");
        }
        LambdaUpdateWrapper<RichBrandContentPublicDetails> updateWrapperDetails = new LambdaUpdateWrapper<>();
        updateWrapperDetails.set(RichBrandContentPublicDetails::getStatus,Integer.parseInt(PublicEnums.PublishRunStatus.RUNING.getCode()));
        updateWrapperDetails.eq(RichBrandContentPublicDetails::getId,richBrandContentPublicDetails.getId());
        richBrandContentPublicDetailsService.update(updateWrapperDetails);
        if (params.containsKey("richBrandContentPublic")){
            richBrandContentPublic=(RichBrandContentPublic) params.get("richBrandContentPublic");
        }else {
            LambdaQueryWrapper<RichBrandContentPublic> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(RichBrandContentPublic::getBussId, richBrandContentPublicDetails.getBussId());
            queryWrapper.last("limit 1");
            richBrandContentPublic = getOne(queryWrapper);
        }
        if (richBrandContentPublic == null) {
            return R.fail("发布任务不存在");
        }
        RichBrandAccount richBrandAccount = new RichBrandAccount();
        richBrandAccount.setId(richBrandContentPublicDetails.getAccountId());
        richBrandAccount.setCookie(richBrandContentPublicDetails.getUserCookie());
        richBrandAccount.setUserId(richBrandContentPublicDetails.getUserId());
        richBrandAccount.setUserName(richBrandContentPublicDetails.getUserName());
        richBrandAccount.setPlatformType(richBrandContentPublicDetails.getPlatformType());

        String videoUrl = StrUtil.isNotBlank(richBrandContentPublicDetails.getSendPath())?richBrandContentPublicDetails.getSendPath():richBrandContentPublic.getSendPath();

        //获取前端上传上来的所以话题
        List<HashMap> topicList = JSONUtil.toList(richBrandContentPublic.getTopic(), HashMap.class);
       String  platformType= richBrandContentPublicDetails.getPlatformType();
        if (platformType.isEmpty()) {
            return R.fail("缺少平台参数");
        }
        //过滤掉非抖音话题
        List<HashMap> topics = topicList.stream().filter(
                topic -> topic.getOrDefault("platformType", "").toString().equals(platformType)).toList();

        if (!StrUtil.isBlank(richBrandContentPublic.getSendTime()) && !richBrandContentPublic.getSendTime().equals("0")){
            BrandUtils.checkPublishTime( richBrandContentPublic.getSendTime());
        }

        if (videoUrl.isEmpty()) {
            return R.fail("缺少视频参数");
        }
        File coverFile =null;
        try {

            try {
                coverFile = BrandUtils.grabFrameToTempFile(videoUrl);
            } catch (IOException | InterruptedException e) {
                return R.fail("视频解析失败");
            }

            HashMap<String, Object> publicParam = new HashMap<>();
            publicParam.put("title", richBrandContentPublic.getTitle());
            publicParam.put("content", richBrandContentPublic.getContent());
            publicParam.put("cover", coverFile);
            publicParam.put("videoUrl", videoUrl);
            publicParam.put("publishTime", richBrandContentPublic.getSendTime());
            publicParam.put("richBrandAccount", richBrandAccount);
            publicParam.put("publishSource", richBrandContentPublic.getPublishSource());
            publicParam.put("geoTaskId",richBrandContentPublic.getGeoTaskId());
            publicParam.put("topics", topics);
            publicParam.put("bussId", richBrandContentPublic.getBussId());
            publicParam.put("publishType", richBrandContentPublic.getBussType());
            publicParam.put("createdId", richBrandContentPublic.getCreatedId());

            // 遍历平台发布视频
            Optional<PlatformTypeBaseService> serviceOpt = platformServices.stream()
                    .filter(service -> platformType.equals(service.getPlatformType().getCode()))
                    .findFirst();
            if (serviceOpt.isEmpty()) {
                log.info("未找到平台 {} 对应的服务实现，当前平台实现：{}", platformType,platformServices!=null?JSONUtil.toJsonStr(platformServices):"null");
            }
            try {
                // 发布视频
                PlatformTypeBaseService service = serviceOpt.get();
                RichBrandContentPublicDetails res = service.publicOneVideoOneAccount(publicParam);

                log.info("平台 {} 视频发布完成，结果：{}", richBrandContentPublicDetails.getPlatformType(), JSONUtil.toJsonStr(res));
                richBrandContentPublicDetailsService.removeById(richBrandContentPublicDetails.getId());
                richBrandContentPublicDetailsService.save(res);
                if (!res.getStatus().toString().equals(PublicEnums.PublishRunStatus.RUNED.getCode())){
                    return R.fail("视频发布失败", res);
                }
                LambdaUpdateWrapper<RichBrandContentPublic> updateWrapper = new LambdaUpdateWrapper<>();
                updateWrapper.eq(RichBrandContentPublic::getBussId, richBrandContentPublicDetails.getBussId());
                updateWrapper.set(RichBrandContentPublic::getStatus, Integer.parseInt(PublicEnums.PublishRunStatus.RUNED.getCode()));
                updateWrapper.set(RichBrandContentPublic::getSubmitRes, "");
                update(updateWrapper);
                return R.ok();
            } catch (Exception e) {
                log.error("平台 {} 视频发布失败：{}", platformType, e.getMessage(), e);
                return R.fail("视频发布失败") ;
            }

        } finally {

            if (coverFile != null && coverFile.exists()) {
                coverFile.delete();
            }

        }
    }

    /**
     * 根据发布详情id发布
     * @param params
     * @return
     */
    public R<Object> publicByDetailId(HashMap<String, Object> params) {

        log.info("根据发布详情id 发布:param:{}", JSONUtil.toJsonStr(params));
        String detailId = params.get("detailId").toString();
        RichBrandContentPublicDetailsVo richBrandContentPublicDetails = richBrandContentPublicDetailsService.getInfoById(detailId);
        if (richBrandContentPublicDetails == null) {
            return R.fail("发布详情不存在");
        }
        if(richBrandContentPublicDetails.getStatus().toString().equals(PublicEnums.PublishRunStatus.RUNING.getCode())){
            return R.fail("正在发布中");
        }
        LambdaQueryWrapper<RichBrandContentPublic> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(RichBrandContentPublic::getBussId, richBrandContentPublicDetails.getBussId());
        queryWrapper.last("limit 1");
        RichBrandContentPublic richBrandContentPublic = getOne(queryWrapper);
        if (richBrandContentPublic == null) {
            return R.fail("发布任务不存在");
        }
        log.info("发布任务:{}", JSONUtil.toJsonStr(richBrandContentPublic));
        params.put("richBrandContentPublic", richBrandContentPublic);
        params.put("richBrandContentPublicDetails", richBrandContentPublicDetails);

       if (richBrandContentPublic.getBussType().equals(PublicEnums.PublishBussTypeEnum.VIDEO.getCode())) {
           return publicVideoByDetailId(params);

       } else if (richBrandContentPublic.getBussType().equals(PublicEnums.PublishBussTypeEnum.IMAGE.getCode())) {
           return publicImageByDetailId(params);
       }
       return R.fail("不支持的发布类型:{}",richBrandContentPublic.getBussType());
     }

    private List<String> readStringList(Object value) {
        if (!(value instanceof Collection<?> values)) {
            return new ArrayList<>();
        }
        return values.stream()
                .filter(Objects::nonNull)
                .map(String::valueOf)
                .map(String::trim)
                .filter(StrUtil::isNotBlank)
                .toList();
    }

    private List<Long> readAccountIds(HashMap<String, Object> params) {
        if (!params.containsKey("accountIds")) {
            return new ArrayList<>();
        }

        Object value = params.get("accountIds");
        if (!(value instanceof Collection<?> values)) {
            throw new IllegalArgumentException("accountIds 必须是数组");
        }

        LinkedHashSet<Long> accountIds = new LinkedHashSet<>();
        for (Object item : values) {
            if (item == null || StrUtil.isBlank(item.toString())) {
                continue;
            }
            try {
                long accountId = Long.parseLong(item.toString().trim());
                if (accountId <= 0) {
                    throw new NumberFormatException();
                }
                accountIds.add(accountId);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("accountIds 包含无效账号ID");
            }
        }

        if (accountIds.isEmpty()) {
            throw new IllegalArgumentException("请选择发布账号");
        }
        return new ArrayList<>(accountIds);
    }

    private List<RichBrandAccount> resolvePublishAccounts(HashMap<String, Object> params,
                                                           List<String> platformTypes,
                                                           Long currentUserId,
                                                           Integer legacyLimit) {
        boolean targeted = params.containsKey("accountIds");
        List<Long> requestedAccountIds = readAccountIds(params);

        LambdaQueryWrapper<RichBrandAccount> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(RichBrandAccount::getPublishStatus,
                Integer.parseInt(PublicEnums.PublishStatus.Yes.getCode()));
        queryWrapper.in(RichBrandAccount::getPlatformType, platformTypes);
        queryWrapper.eq(RichBrandAccount::getCreatedId, currentUserId);

        if (targeted) {
            queryWrapper.eq(RichBrandAccount::getTaskStatus,
                    Integer.parseInt(PublicEnums.TaskStatus.YES.getCode()));
            queryWrapper.in(RichBrandAccount::getId, requestedAccountIds);
        } else if (legacyLimit != null) {
            queryWrapper.last("LIMIT " + legacyLimit);
        }

        List<RichBrandAccount> accounts = new ArrayList<>(richBrandAccountService.list(queryWrapper));
        if (accounts.isEmpty()) {
            throw new IllegalArgumentException("未找到可发布账号，请先完成平台登录");
        }

        if (targeted) {
            Set<Long> actualIds = accounts.stream()
                    .map(RichBrandAccount::getId)
                    .collect(Collectors.toSet());
            if (actualIds.size() != requestedAccountIds.size()
                    || !actualIds.containsAll(requestedAccountIds)) {
                throw new IllegalArgumentException("所选账号不存在、登录失效或无发布权限");
            }

            Map<Long, Integer> requestedOrder = new HashMap<>();
            for (int i = 0; i < requestedAccountIds.size(); i++) {
                requestedOrder.put(requestedAccountIds.get(i), i);
            }
            accounts.sort(Comparator.comparingInt(account -> requestedOrder.get(account.getId())));
        }
        return accounts;
    }

    /**
     * 图片发布  (定时发布 快手不生效)
     * @param params
     * @return
     */
    @Transactional
    public R<Object>  publicImageTask(HashMap<String, Object> params) {
        log.info("图片发布开始:param:{}", JSONUtil.toJsonStr(params));
        List<String> platformTypeList = new ArrayList<>(new LinkedHashSet<>(
                readStringList(params.get("platformTypes"))));
        if (platformTypeList.isEmpty()) {
            return R.fail("缺少平台类型参数");
        }

        List<String> images = readStringList(params.get("images"));
        if (images.isEmpty()) {
            return R.fail("缺少图片参数");
        }

        Long currentUserId = SecurityUtil.getCurrentUserId();
        if (currentUserId == null) {
            return R.fail("请先登录");
        }

        List<RichBrandAccount> richBrandAccounts;
        try {
            richBrandAccounts = resolvePublishAccounts(params, platformTypeList, currentUserId, null);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }

        RichBrandContentPublic richBrandContentPublic = new RichBrandContentPublic();
        try {
            //获取前端上传上来的所以话题
            List<HashMap<String, String>> topicList = (List<HashMap<String, String>>) params.getOrDefault("topics", new ArrayList<>());
            richBrandContentPublic.setContent(params.getOrDefault("content", "").toString());
            richBrandContentPublic.setPlatformType(JSONUtil.toJsonStr(platformTypeList));
            richBrandContentPublic.setTitle(params.getOrDefault("title", "").toString());
            richBrandContentPublic.setBussType(PublicEnums.PublishBussTypeEnum.IMAGE.getCode());
            richBrandContentPublic.setBussId(SnowFlake.nextId());
            richBrandContentPublic.setSendTime(params.getOrDefault("publishTime", "").toString());
            richBrandContentPublic.setTopic(JSONUtil.toJsonStr(topicList));
            richBrandContentPublic.setPublishSource(params.getOrDefault("publishSource", "").toString());
            richBrandContentPublic.setSendPath(JSONUtil.toJsonStr(images));
            richBrandContentPublic.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.NO.getCode()));
            richBrandContentPublic.setCreatedId(currentUserId);
            this.save(richBrandContentPublic);

            List<RichBrandContentPublicDetails> listPublicDetails = new ArrayList<>();
            for (RichBrandAccount richBrandAccount : richBrandAccounts) {
                RichBrandContentPublicDetails publicDetails = new RichBrandContentPublicDetails();
                publicDetails.setAccountId(richBrandAccount.getId());
                publicDetails.setPlatformType(richBrandAccount.getPlatformType());
                publicDetails.setBussId(richBrandContentPublic.getBussId());
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.NO.getCode()));
                publicDetails.setCreatedId(richBrandContentPublic.getCreatedId());
                publicDetails.setTitle(richBrandContentPublic.getTitle());
                publicDetails.setContent(richBrandContentPublic.getContent());
                listPublicDetails.add(publicDetails);
            }
            richBrandContentPublicDetailsService.saveBatch(listPublicDetails);

            taskQueueManager.submitTask(richBrandContentPublic.getBussId().toString(),"图片发布任务", TaskType.TaskTypeEnum.PublicContentTask.getCode(),richBrandContentPublic);
            log.info("图片发布任务提交完成,BussId:{}", richBrandContentPublic.getBussId());
            return R.ok( richBrandContentPublic.getBussId());
        } catch (Exception e) {
            log.error("图片发布任务提交异常：{}", e.getMessage(),e);
            return R.fail();
        }

    }

    /**
     * 视频发布 (定时发布 快手不生效)
     * @param params
     * @return
     */
    @Override

    public R<Object> publicVideoTask(HashMap<String, Object> params) {
        log.info("视频发布开始:param:{}", JSONUtil.toJsonStr(params));
        // 参数校验
        List<String> platformTypeList = new ArrayList<>(new LinkedHashSet<>(
                readStringList(params.get("platformTypes"))));
        if (platformTypeList.isEmpty()) {
            return R.fail("缺少平台类型参数");
        }

        String videoUrl = params.getOrDefault("videoUrl", "").toString();
        if (videoUrl.isEmpty()) {
            return R.fail("缺少视频参数");
        }

        Long currentUserId = SecurityUtil.getCurrentUserId();
        if (currentUserId == null) {
            return R.fail("请先登录");
        }

        String publishSource = params.getOrDefault("publishSource", "").toString();
        String geoTaskId = params.getOrDefault("geoTaskId", "").toString();
        boolean geoPublish = StrUtil.isNotBlank(geoTaskId)
                || PublicEnums.PublishSource.GEO.getCode().equals(publishSource);
        List<String> videoUrlList = readStringList(params.get("videoUrls"));
        if (geoPublish && videoUrlList.isEmpty()) {
            videoUrlList = Arrays.stream(videoUrl.split(","))
                    .map(String::trim)
                    .filter(StrUtil::isNotBlank)
                    .toList();
        }
        if (geoPublish && videoUrlList.isEmpty()) {
            return R.fail("GEO发布缺少视频列表");
        }

        List<RichBrandAccount> richBrandAccounts;
        try {
            Integer legacyLimit = geoPublish && !params.containsKey("accountIds")
                    ? videoUrlList.size()
                    : null;
            richBrandAccounts = resolvePublishAccounts(params, platformTypeList, currentUserId, legacyLimit);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
        if (geoPublish && params.containsKey("accountIds")
                && richBrandAccounts.size() != videoUrlList.size()) {
            return R.fail("GEO视频数量必须与所选账号数量一致");
        }

        RichBrandContentPublic richBrandContentPublic = new RichBrandContentPublic();
        try {
            // 获取话题
            List<HashMap<String, String>> topicList = (List<HashMap<String, String>>) params.getOrDefault("topics", Collections.emptyList());
            // 设置发布信息
            richBrandContentPublic.setContent(params.getOrDefault("content", "").toString());
            richBrandContentPublic.setPlatformType(JSONUtil.toJsonStr(platformTypeList));
            richBrandContentPublic.setTitle(params.getOrDefault("title", "").toString());
            richBrandContentPublic.setBussType(PublicEnums.PublishBussTypeEnum.VIDEO.getCode());
            richBrandContentPublic.setBussId(SnowFlake.nextId());
            richBrandContentPublic.setSendTime(params.getOrDefault("publishTime", "").toString());
            richBrandContentPublic.setTopic(JSONUtil.toJsonStr(topicList));
            richBrandContentPublic.setSendPath(geoPublish ? String.join(",", videoUrlList) : videoUrl);
            richBrandContentPublic.setPublishSource(publishSource);
            richBrandContentPublic.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.NO.getCode()));
            richBrandContentPublic.setGeoTaskId(geoTaskId);
            if (StrUtil.isNotBlank(geoTaskId)){
                richBrandContentPublic.setPublishSource(PublicEnums.PublishSource.GEO.getCode());
            }
            richBrandContentPublic.setCreatedId(currentUserId);
            save(richBrandContentPublic);

            log.info("视频发布任务提交开始,BussId:{},richBrandAccounts:{},videoUrlList:{}",
                    richBrandContentPublic.getBussId(), richBrandAccounts.size(), videoUrlList.size());
            List<RichBrandContentPublicDetails> listPublicDetails = new ArrayList<>();
            for (RichBrandAccount richBrandAccount : richBrandAccounts) {
                RichBrandContentPublicDetails publicDetails = new RichBrandContentPublicDetails();
                publicDetails.setAccountId(richBrandAccount.getId());
                publicDetails.setPlatformType(richBrandAccount.getPlatformType());
                publicDetails.setBussId(richBrandContentPublic.getBussId());
                publicDetails.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.NO.getCode()));
                publicDetails.setCreatedId(richBrandContentPublic.getCreatedId());
                listPublicDetails.add(publicDetails);
            }
            richBrandContentPublicDetailsService.saveBatch(listPublicDetails);
            taskQueueManager.submitTask(richBrandContentPublic.getBussId().toString(), "视频发布任务", TaskType.TaskTypeEnum.PublicContentTask.getCode(), richBrandContentPublic);
            log.info("视频发布任务提交完成,BussId:{}", richBrandContentPublic.getBussId());
            return R.ok( richBrandContentPublic.getBussId());
        } catch (Exception e) {
            log.error("视频发布任务提交异常：{}", e.getMessage(), e);
        }
        return R.fail();
    }


    public R<Object> publicVideoTaskOld(HashMap<String, Object> params) {
        log.info("视频发布开始:param:{}", JSONUtil.toJsonStr(params));
        // 参数校验
        List<String> platformTypeList = (List<String>) params.getOrDefault("platformTypes", Collections.emptyList());
        if (platformTypeList.isEmpty()) {
            return R.fail("缺少平台类型参数");
        }

        String videoUrl = params.getOrDefault("videoUrl", "").toString();
        if (videoUrl.isEmpty()) {
            return R.fail("缺少视频参数");
        }

        RichBrandContentPublic richBrandContentPublic = new RichBrandContentPublic();
        try {
            // 获取话题
            List<HashMap<String, String>> topicList = (List<HashMap<String, String>>) params.getOrDefault("topics", Collections.emptyList());
            // 设置发布信息
            richBrandContentPublic.setContent(params.getOrDefault("content", "").toString());
            richBrandContentPublic.setPlatformType(JSONUtil.toJsonStr(platformTypeList));
            richBrandContentPublic.setTitle(params.getOrDefault("title", "").toString());
            richBrandContentPublic.setBussType(PublicEnums.PublishBussTypeEnum.VIDEO.getCode());
            richBrandContentPublic.setBussId(SnowFlake.nextId());
            richBrandContentPublic.setSendTime(params.getOrDefault("publishTime", "").toString());
            richBrandContentPublic.setTopic(JSONUtil.toJsonStr(topicList));
            richBrandContentPublic.setSendPath(videoUrl);
            richBrandContentPublic.setPublishSource(params.getOrDefault("publishSource", "").toString());
            richBrandContentPublic.setStatus(Integer.parseInt(PublicEnums.PublishRunStatus.NO.getCode()));
            richBrandContentPublic.setGeoTaskId(params.getOrDefault("geoTaskId", "").toString());
            log.info("视频发布任务提交完成,BussId:{}", richBrandContentPublic.getBussId());
            save(richBrandContentPublic);
            taskQueueManager.submitTask(richBrandContentPublic.getBussId().toString(), "视频发布任务", TaskType.TaskTypeEnum.PublicContentTask.getCode(), richBrandContentPublic);
            return R.ok( richBrandContentPublic.getBussId());
        } catch (Exception e) {
            log.error("视频发布任务提交异常：{}", e.getMessage(), e);
        }
        return R.fail();
    }


    @Override
    public R<Object> getTopic( HashMap<String, Object> params) {
        log.info("getTopic params: {}", params);
        List<CompletableFuture<Void>> futures = new ArrayList<>();
        String content= (String) params.getOrDefault("content","");
        String title= (String) params.getOrDefault("title","");
        List<String> platformTypes= (List) params.getOrDefault("platformTypes",new ArrayList<>());
        if (content.isEmpty() || title.isEmpty()){
            return R.fail("请输入标题和内容");
        }
        // 共享的线程安全集合（用于收集结果）
        List<List<HashMap<String, Object>>> dataMapList = Collections.synchronizedList(new ArrayList<>());
        List<HashMap<String, Object>> dataMapTotal = Collections.synchronizedList(new ArrayList<>());
        List<LinkedHashSet<String>> namesList = Collections.synchronizedList(new ArrayList<>());
        List<HashMap<String, Object>> account = richBrandAccountService.getPlatformLastOnlineAccount();
        List<PlatformTypeBaseService> platformServicesTmp = new ArrayList<>();
        if (!platformTypes.isEmpty()){
            for (String platformType : platformTypes) {
                List<PlatformTypeBaseService>  tmp = platformServices.stream().filter(item -> item.getPlatformType().getCode().equals(platformType)).toList();
                platformServicesTmp.addAll( tmp);
            }
        }else {
            platformServicesTmp.addAll(platformServices);
        }
        List<String> keywords= getKeywordTopicExtract(params);
        log.info("getTopic keywords: {}", keywords);
        Long batchId= SnowFlake.nextId();
        for (String keyword : keywords) {
            if (keyword.isEmpty()) {
                continue;
            }
            for (PlatformTypeBaseService service : platformServicesTmp) {
                // 提交异步任务
                CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                    try {
                        // 1. 筛选账号（注意：account 是只读的，可安全共享）
                        List<HashMap<String, Object>> accountTmps = account.stream()
                                .filter(item -> item.getOrDefault("platform_type", "")
                                        .equals(service.getPlatformType().getCode()))
                                .toList();

                        if (accountTmps.isEmpty()) {
                            return; // 跳过
                        }

                        // 2. 构造参数
                        HashMap<String, Object> paramsTemp = new HashMap<>();
                        paramsTemp.put("accountId", accountTmps.get(0).getOrDefault("id", ""));
                        paramsTemp.put("keyword", keyword);
                        paramsTemp.put("cookie", accountTmps.get(0).getOrDefault("cookie", ""));
                        paramsTemp.put("batchId", batchId);
                        // 3. 调用远程服务（可能耗时）
                        HashMap<String, Object> result = service.getTopic(paramsTemp);

                        // 4. 判断是否支持 & 有数据
                        if ((Boolean) result.getOrDefault("isSupport", false)) {
                            Object data = result.get("data");
                            if (data instanceof List) {
                                @SuppressWarnings("unchecked")
                                List<HashMap<String, Object>> dataMaps = (List<HashMap<String, Object>>) data;
                                dataMapTotal.addAll(dataMaps);
                                // 5. 安全添加到共享列表
                               // dataMapList.add(dataMaps);

//                                LinkedHashSet<String> names = new LinkedHashSet<>();
//                                for (HashMap<String, Object> dataMap : dataMaps) {
//                                    names.add(dataMap.getOrDefault("name", "").toString());
//                                }
//                                namesList.add(names);
                            }
                        }
                    } catch (Exception e) {
                        // 记录日志，避免任务静默失败
                        log.error("getTopic async task failed for keyword={}, platform={}",
                                keyword, service.getPlatformType().getCode(), e);
                    }
                }, executor);

                futures.add(future);
            }
        }

        // 等待所有任务完成
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

        Map<String, List<HashMap<String, Object>>> groupedByPlatformType =
                dataMapTotal.stream()
                        .collect(Collectors.groupingBy(
                                item -> (String) item.getOrDefault("platformType", "unknown")
                        ));
        for (List<HashMap<String, Object>> dataMaps : groupedByPlatformType.values()) {
            LinkedHashSet<String> names = new LinkedHashSet<>();
            for (HashMap<String, Object> dataMap : dataMaps) {
                names.add(dataMap.getOrDefault("name", "").toString());
            }
            namesList.add(names);
            dataMapList.add(dataMaps);
        }
        // 后续逻辑不变
        List<String> intersection = intersectionAsList(namesList);
        List<HashMap<String, Object>> listResult = new ArrayList<>();
        for (String name : intersection) {
            for (List<HashMap<String, Object>> dataMaps : dataMapList) {
                List<HashMap<String, Object>> list = dataMaps.stream()
                        .filter(dataMap -> dataMap.getOrDefault("name", "").toString().equals(name))
                        .toList();
                if (!list.isEmpty()) {
                    listResult.addAll(list);
                }
            }
        }

        Map<String, List<HashMap<String, Object>>> groupedByPlatformTypeRes =
                listResult.stream()
                        .collect(Collectors.groupingBy(
                                item -> (String) item.getOrDefault("platformType", "unknown")
                        ));

        return R.ok(groupedByPlatformTypeRes);
    }

    public static List<String> intersectionAsList(List<LinkedHashSet<String>> namesList) {
        if (namesList == null || namesList.isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> intersection = namesList.get(0);
        for (int i = 1; i < namesList.size(); i++) {
            intersection.retainAll(new HashSet<>(namesList.get(i)));
            if (intersection.isEmpty()) break;
        }
        return new ArrayList<>(intersection);
    }

    private final ObjectMapper objectMapper = new ObjectMapper();


    public R<Object>  polishTitle( HashMap<String, Object> params) {

        //String platform = (String) params.getOrDefault("platformType","");
        // PublicEnums.PlatformType platformType = PublicEnums.PlatformType.valueOf(platform);
        String title = (String) params.getOrDefault("title", "");
        HashMap<String, Object> bodyData = new HashMap<>();
        List<String> platformTypes = new ArrayList<>();
        platformTypes.add("快手");
        platformTypes.add("小红书");
        bodyData.put("platform", platformTypes);
        bodyData.put("title", title);
        JsonNode root = null;
        String body = "";
        try {
            // 【最小范围改造】try-with-resources包裹请求执行，JVM自动管理HttpResponse，自动释放资源
            try (HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getOwnPolishTitleUrl())
                    .timeout(100000)       // 100秒超时，保留原配置
                    .body(JSONUtil.toJsonStr(bodyData))
                    .execute()) {
                // 原有状态判断、响应体获取逻辑100%保留
                if (!response.isOk()) {
                    log.error("polishContent 三方接口调用失败,HTTP 请求失败，状态码: " + response.getStatus());
                    return R.fail("三方接口调用失败");
                }
                body = BrandUtils.fixMojibake(response.body());
                root = objectMapper.readTree(body);
            }
        } catch (JsonProcessingException e) {
            // 原有异常捕获逻辑完全保留
            return R.fail("三方接口调用失败");
        }

        int code = root.path("state").asInt();
        if (code != 200) {
            log.error("polishContent 三方接口调用失败,body: " + body);
            return R.fail("三方接口调用失败");
        }
        JsonNode result = root.path("result");
        return R.ok(result);
    }

    public R<Object>  polishContent( HashMap<String, Object> params) {

        //String platform = (String) params.getOrDefault("platformType","");
        // PublicEnums.PlatformType platformType = PublicEnums.PlatformType.valueOf(platform);
        String content = (String) params.getOrDefault("content", "");
        HashMap<String, Object> bodyData = new HashMap<>();
        List<String> platformTypes = new ArrayList<>();
        platformTypes.add("快手");
        platformTypes.add("小红书");
        platformTypes.add("抖音");
        bodyData.put("platform", platformTypes);
        bodyData.put("content", content);
        String body = "";
        JsonNode root = null;
        try {
            // 【最小范围改造】try-with-resources包裹请求执行，JVM自动管理HttpResponse，自动释放资源
            try (HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getOwnPolishContentUrl())
                    .timeout(100000)       // 100秒超时，保留原配置
                    .body(JSONUtil.toJsonStr(bodyData))
                    .execute()) {
                // 原有状态判断、响应体获取、JSON解析逻辑100%保留，无任何修改
                if (!response.isOk()) {
                    log.error("polishContent 三方接口调用失败,HTTP 请求失败，状态码: " + response.getStatus());
                    return R.fail("三方接口调用失败");
                }
                body = BrandUtils.fixMojibake(response.body());
                root = objectMapper.readTree(body);
            }
        } catch (JsonProcessingException e) {
            // 原有异常捕获逻辑完全保留
            return R.fail("三方接口调用失败");
        }
        int code = root.path("state").asInt();
        if (code != 200) {
            log.error("polishContent 三方接口调用失败,body: " + body);
            return R.fail("三方接口调用失败");
        }
        JsonNode result = root.path("result");
        return R.ok(result);
    }

    public List<String> getKeywordTopicExtract(HashMap<String, Object>  params) {
        String content = (String) params.getOrDefault("content", "");
        String title = (String) params.getOrDefault("title", "");
        int count = (int) params.getOrDefault("count", 5);

        HashMap<String, Object> bodyData = new HashMap<>();
        List<String> platformTypes = new ArrayList<>();
        platformTypes.add("快手");
        platformTypes.add("小红书");
        platformTypes.add("抖音");
        bodyData.put("platform", platformTypes);
        bodyData.put("title", title);
        bodyData.put("content", content);
        bodyData.put("count", count);
        JsonNode root = null;
        String body = "";

        try {
            // 【最小范围改造】try-with-resources包裹请求执行，JVM自动管理HttpResponse，自动释放资源
            try (HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getOwnKeywordTopicExtractUrl())
                    .timeout(100000)       // 100秒超时，保留原配置
                    .body(JSONUtil.toJsonStr(bodyData))
                    .execute()) {
                // 原有状态判断、响应体获取、JSON解析逻辑100%保留，无任何修改
                if (!response.isOk()) {
                    log.error("getKeywordTopicExtract 三方接口调用失败,HTTP 请求失败，状态码: " + response.getStatus());
                    return new ArrayList<>();
                }
                body = BrandUtils.fixMojibake(response.body());
                root = objectMapper.readTree(body);
            }
        } catch (JsonProcessingException e) {
            // 原有异常捕获逻辑完全保留
            return new ArrayList<>();
        }
        int code = root.path("state").asInt();
        if (code != 200) {
            log.error("polishContent 三方接口返回失败,body: " + body);
            return new ArrayList<>();
        }
        JsonNode keywords = root.path("result").get("keywords");
        List<String> result = new ArrayList<>();
        if (keywords.isArray()) {
            for (JsonNode keyword : keywords) {
                if (keyword.isTextual()) {
                    result.add(keyword.asText());
                }
            }
        }
        return result;
    }

    /**
     * 根据标题和内容生成多个标题内容
     * @param params
     * @return
     */
    public List<HashMap<String,Object>> titleContentGeneratet(HashMap<String, Object>  params){
        String content= (String) params.getOrDefault("content","");
        String title= (String) params.getOrDefault("title","");
        int count= (int) params.getOrDefault("count",5);
        String taskId= (String) params.getOrDefault("taskId","");
        HashMap<String,Object> bodyData = new HashMap<>();

        bodyData.put("title", title);
        bodyData.put("core_topic", content);
        bodyData.put("quantity", count);
        bodyData.put("task_id", taskId);
        JsonNode root = null;
        String body = "";

        try {
            try (HttpResponse response = HttpRequest.post(PublicMoreApiConfig.getOwnContentGeneratetUrl())
                    .timeout(100000)       // 100秒超时，保留原配置
                    .body(JSONUtil.toJsonStr(bodyData))
                    .execute()) {
                // 原有状态判断、响应体获取、JSON解析逻辑100%保留，仅移除手动close()
                if (!response.isOk()) {
                    log.error("titleContentGeneratet 三方接口调用失败,HTTP 请求失败，状态码: " + response.getStatus());
                    return new ArrayList<>();
                }
                body = BrandUtils.fixMojibake(response.body());
                root = objectMapper.readTree(body);
            }
        } catch (JsonProcessingException e) {
            // 原有异常捕获逻辑完全保留
            return new ArrayList<>();
        }

        int code = root.path("status").asInt();
        if (code != 200){
            log.error("titleContentGeneratet 三方接口返回失败,body: " + body);
            return new ArrayList<>();
        }
        log.info("titleContentGeneratet 三方接口返回成功,body: " + body);
        JsonNode items = root.path("content").path("items");
        List<HashMap<String,Object>> result = new ArrayList<>();
        if (items.isArray()) {
            for (JsonNode item : items) {
                HashMap<String,Object> itemMap = new HashMap<>();
                itemMap.put("title", item.path("title").asText());
                itemMap.put("content", item.path("body").asText());
                result.add(itemMap);
            }
        }
        return result;
    }

}
