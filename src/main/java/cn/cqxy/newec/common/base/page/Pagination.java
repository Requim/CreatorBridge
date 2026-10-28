package cn.cqxy.newec.common.base.page;

import lombok.Data;

import java.io.Serializable;

/**
 * @author 12515
 * @date 2025/12/3 23:10
 * @description: TODO 
 * @version 1.0
 */
@Data
public class Pagination implements Serializable {
    //当前页数
    private Integer page;
    //总行数
    private Integer total;
    //每页条数
    private Integer size = 10; //默认分页值为每页10项

    public Pagination() {
    }

    public Pagination(int page) {
        this.page = page;
    }

    public Pagination(Integer page, Integer total, Integer size) {
        this.page = page;
        this.total = total;
        this.size = size;
    }

    public Pagination(Integer page, Integer total) {
        this.page = page;
        this.total = total;
    }
}
