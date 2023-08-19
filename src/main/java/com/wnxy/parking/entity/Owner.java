package com.wnxy.parking.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 
 * </p>
 *
 * @author Jet
 * @since 2023-08-18
 */
@Getter
@Setter
  @TableName("owner")
@ApiModel(value = "Owner对象", description = "")
public class Owner implements Serializable {

    private static final long serialVersionUID = 1L;

      @TableId(value = "id", type = IdType.AUTO)
      private Integer id;

    private String username;

    private String tel;

    private Integer sex;

      @ApiModelProperty("身份证")
      private String identity;

      @ApiModelProperty("房屋外键")
      private Integer houseId;

      @ApiModelProperty("备注")
      private String remarks;

    private String password;


}
