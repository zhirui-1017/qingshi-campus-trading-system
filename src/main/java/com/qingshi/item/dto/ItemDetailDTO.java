package com.qingshi.item.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
public class ItemDetailDTO extends ItemDTO {

    private String sellerNickname;
    private String sellerAuthStatus;
    private Boolean sellerCertified;
    private Integer sellerCreditScore;
    private String sellerCreditLevel;
    private String sellerCreditLevelLabel;
    private BigDecimal sellerAverageRating;
    private Long sellerReviewCount;
    private List<ItemDTO> relatedItems;
    private String riskWarning;
}
