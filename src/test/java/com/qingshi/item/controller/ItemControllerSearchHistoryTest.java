package com.qingshi.item.controller;

import com.qingshi.auth.service.AuthService;
import com.qingshi.item.service.ItemImageStorageService;
import com.qingshi.item.service.ItemPublishConfigService;
import com.qingshi.item.service.ItemService;
import com.qingshi.item.service.SearchHistoryService;
import com.qingshi.review.service.ReviewService;
import com.qingshi.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ItemControllerSearchHistoryTest {

    private AuthService authService;
    private SearchHistoryService searchHistoryService;
    private MockMvc mockMvc;
    private User currentUser;

    @BeforeEach
    void setUp() {
        authService = mock(AuthService.class);
        searchHistoryService = mock(SearchHistoryService.class);
        ItemService itemService = mock(ItemService.class);
        ItemPublishConfigService configService = mock(ItemPublishConfigService.class);
        ItemImageStorageService imageStorageService = mock(ItemImageStorageService.class);
        ReviewService reviewService = mock(ReviewService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new ItemController(
                authService,
                itemService,
                configService,
                imageStorageService,
                searchHistoryService,
                reviewService
        )).build();
        currentUser = new User();
        currentUser.setId(7L);
        when(authService.currentUser(any(HttpServletRequest.class))).thenReturn(currentUser);
    }

    @Test
    void getSearchHistoryUsesSpecifiedPath() throws Exception {
        when(searchHistoryService.list(currentUser)).thenReturn(List.of("教材", "耳机"));

        mockMvc.perform(get("/api/item/search-history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data[0]").value("教材"))
                .andExpect(jsonPath("$.data[1]").value("耳机"));
    }

    @Test
    void postSearchHistoryRecordsKeywordAndReturnsLatestList() throws Exception {
        when(searchHistoryService.list(currentUser)).thenReturn(List.of("教材", "耳机"));

        mockMvc.perform(post("/api/item/search-history")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"keyword":"教材"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0]").value("教材"));

        verify(searchHistoryService).record(currentUser, "教材");
    }
}
