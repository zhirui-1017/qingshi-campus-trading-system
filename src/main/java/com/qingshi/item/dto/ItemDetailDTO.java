package com.qingshi.item.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ItemDetailDTO extends ItemDTO {

    private String sellerNickname;
    private String sellerAuthStatus;
    private Integer sellerCreditScore;
}
