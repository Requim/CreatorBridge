package cn.cqxy.newec.brand.mapper;

    
    


import cn.cqxy.newec.common.base.mvc.RichBaseMapper;
import org.apache.ibatis.annotations.Mapper;
import cn.cqxy.newec.brand.entity.RichBrandGeoAnalysisTask;
import cn.cqxy.newec.brand.bo.RichBrandGeoAnalysisTaskQuery;
import cn.cqxy.newec.brand.vo.RichBrandGeoAnalysisTaskVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;


/**
 * 竞品分析任务表Mapper接口
 */
@Mapper
public interface RichBrandGeoAnalysisTaskMapper extends RichBaseMapper<RichBrandGeoAnalysisTask,RichBrandGeoAnalysisTaskVo> {

/**
     * 自定义SQL分页查询 - 基于注解方式
     *
     * @param page 分页参数
     * @param query 查询条件
     * @return 分页结果
     */
    @Select("""
        <script>
        SELECT t.`id`, t.`account_ids`, t.`account_names`, t.`product_names`, t.`target_region`, t.`industry_category`, t.`target_platform`, t.`analysis_days`, t.`status`, t.`competitor_account_ids`, t.`competitor_account_names`, t.`created_id`, t.`created_time`, t.`updated_id`, t.`updated_time`, t.`remark` 
        FROM rich_brand_geo_analysis_task t 
        <where> 
        
                                                                  <if test='query.id != null and query.id != "" '>
                                AND t.id = #{query.id} 
                            </if> 
                                                      <if test='query.accountIds != null and query.accountIds != "" '>
                                AND t.account_ids = #{query.accountIds} 
                            </if> 
                                                      <if test='query.accountNames != null and query.accountNames != ""'>
                                AND t.account_names LIKE CONCAT('%', #{query.accountNames}, '%') 
                            </if> 
                                                      <if test='query.productNames != null and query.productNames != ""'>
                                AND t.product_names LIKE CONCAT('%', #{query.productNames}, '%') 
                            </if> 
                                                      <if test='query.targetRegion != null and query.targetRegion != "" '>
                                AND t.target_region = #{query.targetRegion} 
                            </if> 
                                                      <if test='query.industryCategory != null and query.industryCategory != "" '>
                                AND t.industry_category = #{query.industryCategory} 
                            </if> 
                                                      <if test='query.targetPlatform != null and query.targetPlatform != "" '>
                                AND t.target_platform = #{query.targetPlatform} 
                            </if> 
                                                      <if test='query.analysisDays != null and query.analysisDays != "" '>
                                AND t.analysis_days = #{query.analysisDays} 
                            </if> 
                                                      <if test='query.status != null and query.status != "" '>
                                AND t.status = #{query.status} 
                            </if> 
                                                      <if test='query.competitorAccountIds != null and query.competitorAccountIds != "" '>
                                AND t.competitor_account_ids = #{query.competitorAccountIds} 
                            </if> 
                                                      <if test='query.competitorAccountNames != null and query.competitorAccountNames != ""'>
                                AND t.competitor_account_names LIKE CONCAT('%', #{query.competitorAccountNames}, '%') 
                            </if> 
                                                      <if test='query.createdId != null and query.createdId != "" '>
                                AND t.created_id = #{query.createdId} 
                            </if> 
                                                      <if test='query.createdTime != null and query.createdTime != "" '>
                                AND t.created_time = #{query.createdTime} 
                            </if> 
                                                      <if test='query.updatedId != null and query.updatedId != "" '>
                                AND t.updated_id = #{query.updatedId} 
                            </if> 
                                                      <if test='query.updatedTime != null and query.updatedTime != "" '>
                                AND t.updated_time = #{query.updatedTime} 
                            </if> 
                                                      <if test='query.remark != null and query.remark != "" '>
                                AND t.remark = #{query.remark} 
                            </if> 
        </where> 
        ORDER BY t.created_time DESC 
        </script>
        """)
    Page<RichBrandGeoAnalysisTaskVo> selectPageByQuery(Page<RichBrandGeoAnalysisTaskVo> page, @Param("query") RichBrandGeoAnalysisTaskQuery query,@Param("orderByClause") String orderByClause);
}

