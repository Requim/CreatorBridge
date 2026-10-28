package cn.cqxy.newec.brand.mapper;

    
    


import cn.cqxy.newec.common.base.mvc.RichBaseMapper;
import org.apache.ibatis.annotations.Mapper;
import cn.cqxy.newec.brand.entity.RichBrandSysUser;
import cn.cqxy.newec.brand.bo.RichBrandSysUserQuery;
import cn.cqxy.newec.brand.vo.RichBrandSysUserVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.Optional;


/**
 * 系统用户表Mapper接口
 */
@Mapper
public interface RichBrandSysUserMapper extends RichBaseMapper<RichBrandSysUser,RichBrandSysUserVo> {

/**
     * 自定义SQL分页查询 - 基于注解方式
     *
     * @param page 分页参数
     * @param query 查询条件
     * @return 分页结果
     */
    @Select("""
        <script>
        SELECT t.`id`, t.`account`, t.`password`, t.`user_name` 
        FROM rich_brand_sys_user t 
        <where> 
        
                                                                  <if test='query.id != null and query.id != "" '>
                                AND t.id = #{query.id} 
                            </if> 
                                                      <if test='query.account != null and query.account != "" '>
                                AND t.account = #{query.account} 
                            </if> 
                                                      <if test='query.password != null and query.password != "" '>
                                AND t.password = #{query.password} 
                            </if> 
                                                      <if test='query.userName != null and query.userName != ""'>
                                AND t.user_name LIKE CONCAT('%', #{query.userName}, '%') 
                            </if> 
        </where> 
        ORDER BY t.created_time DESC 
        </script>
        """)
    Page<RichBrandSysUserVo> selectPageByQuery(Page<RichBrandSysUserVo> page, @Param("query") RichBrandSysUserQuery query);

    // 根据account查询用户
    @Select("SELECT * FROM rich_brand_sys_user WHERE account = #{account} LIMIT 1")
    Optional<RichBrandSysUser> selectByAccount(String account);
}

