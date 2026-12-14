package com.qingshi.item.service;

import com.qingshi.item.config.ItemAuditProperties;
import com.qingshi.item.config.ItemImageProperties;
import com.qingshi.item.dto.CampusDTO;
import com.qingshi.item.dto.CategoryDTO;
import com.qingshi.item.dto.ItemPublishConfigDTO;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ItemPublishConfigServiceTest {

    @Test
    void configLoadsCategoriesCampusesDeliveryMethodsAndUploadLimits() {
        CategoryService categoryService = mock(CategoryService.class);
        CampusService campusService = mock(CampusService.class);
        ItemImageProperties imageProperties = new ItemImageProperties();
        imageProperties.setMaxSizeBytes(12345);
        ItemAuditProperties auditProperties = new ItemAuditProperties();
        auditProperties.setAutoApproveEnabled(true);

        CategoryDTO category = new CategoryDTO();
        category.setId(2L);
        category.setName("教材书籍");
        CampusDTO campus = new CampusDTO();
        campus.setId(10L);
        campus.setName("主校区");
        when(categoryService.listEnabled()).thenReturn(List.of(category));
        when(campusService.listEnabled()).thenReturn(List.of(campus));

        ItemPublishConfigService service = new ItemPublishConfigService(
                categoryService,
                campusService,
                imageProperties,
                auditProperties
        );
        ItemPublishConfigDTO config = service.getConfig();

        assertThat(config.getCategories()).extracting(CategoryDTO::getId).containsExactly(2L);
        assertThat(config.getCampuses()).extracting(CampusDTO::getId).containsExactly(10L);
        assertThat(config.getDeliveryMethods()).extracting("code")
                .containsExactly("CAMPUS_MEET", "SELF_PICKUP", "DORM_DELIVERY");
        assertThat(config.getConditions()).contains("九成新");
        assertThat(config.getMinImages()).isEqualTo(1);
        assertThat(config.getMaxImages()).isEqualTo(9);
        assertThat(config.getMaxImageSizeBytes()).isEqualTo(12345);
        assertThat(config.isAutoApproveEnabled()).isTrue();
    }
}
