package com.qingshi.item.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
public class ItemDetailDTO extends ItemDTO {

    private String sellerNickname;
    private String sellerAuthStatus;
    private Boolean sellerCertified;
    private Integer sellerCreditScore;
    private List<ItemDTO> relatedItems;
    private String riskWarning;
}
