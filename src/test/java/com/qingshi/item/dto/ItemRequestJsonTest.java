package com.qingshi.item.dto;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ItemRequestJsonTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void acceptsImageUrlArrayAndLegacyAliasesForImages() throws Exception {
        CreateItemRequest arrayRequest = objectMapper.readValue(
                "{\"images\":[\"https://img.example.com/a.jpg\"]}",
                CreateItemRequest.class
        );
        CreateItemRequest aliasRequest = objectMapper.readValue(
                "{\"imageUrls\":\"https://img.example.com/b.jpg\"}",
                CreateItemRequest.class
        );

        assertThat(arrayRequest.getImages()).containsExactly("https://img.example.com/a.jpg");
        assertThat(aliasRequest.getImages()).containsExactly("https://img.example.com/b.jpg");
    }
}
