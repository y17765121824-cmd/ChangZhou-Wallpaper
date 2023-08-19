package com.wnxy.parking.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wnxy.parking.entity.Parking;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.Map;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author Jet
 * @since 2023-08-18
 */
public interface IParkingService extends IService<Parking> {

    IPage<Parking> findPage(Integer pageNum, Integer pageSize, Map<String, String> map);
}
