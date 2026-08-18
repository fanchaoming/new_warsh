//package com.laundry.mapper;
//
//import com.baomidou.mybatisplus.core.mapper.BaseMapper;
//import com.laundry.entity.LaundryOrder;
//import org.apache.ibatis.annotations.Mapper;
//
//@Mapper
//public interface LaundryOrderMapper extends BaseMapper<LaundryOrder> {
//}
package com.laundry.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.laundry.dto.OrderDetailResponse;
import com.laundry.entity.LaundryOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface LaundryOrderMapper extends BaseMapper<LaundryOrder> {

    //分页联查：Page 既传分页参数（page/size），又接收结果（records/total）
    IPage<OrderDetailResponse> selectOrderPage(Page<OrderDetailResponse> page,
                                               @Param("status") String status,
                                               @Param("keyword") String keyword);
}
