package com.wnxy.parking.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wnxy.parking.entity.Parking;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.Map;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author Jet
 * @since 2023-08-18
 */
public interface ParkingMapper extends BaseMapper<Parking> {

    IPage<Parking> findPage(IPage<Parking> page,@Param("map") Map<String, String> map);
}
