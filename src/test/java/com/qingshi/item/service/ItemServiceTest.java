package com.qingshi.item.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qingshi.auth.domain.AuthStatus;
import com.qingshi.auth.domain.UserRole;
import com.qingshi.auth.exception.AuthForbiddenException;
import com.qingshi.auth.service.InputSafetyService;
import com.qingshi.common.BusinessException;
import com.qingshi.common.PageResult;
import com.qingshi.item.dto.CreateItemRequest;
import com.qingshi.item.dto.ItemDTO;
import com.qingshi.item.dto.ItemDetailDTO;
import com.qingshi.item.dto.ItemSearchRequest;
import com.qingshi.item.dto.UpdateItemRequest;
import com.qingshi.item.entity.Category;
import com.qingshi.item.entity.Item;
import com.qingshi.item.entity.ItemStatus;
import com.qingshi.item.mapper.CategoryMapper;
import com.qingshi.item.mapper.ItemMapper;
import com.qingshi.user.entity.User;
import com.qingshi.user.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ItemServiceTest {

    private ItemMapper itemMapper;
    private CategoryMapper categoryMapper;
    private UserMapper userMapper;
    private ItemService itemService;

    @BeforeEach
    void setUp() {
        itemMapper = mock(ItemMapper.class);
        categoryMapper = mock(CategoryMapper.class);
        userMapper = mock(UserMapper.class);
        itemService = new ItemService(
                itemMapper,
                categoryMapper,
                userMapper,
                new ObjectMapper(),
                new InputSafetyService()
        );
    }

    @Test
    void createRejectsUnverifiedUser() {
        User user = user(1L, 10L, UserRole.USER, AuthStatus.UNVERIFIED);
        CreateItemRequest request = createRequest();

        assertThatThrownBy(() -> itemService.create(user, request))
                .isInstanceOf(AuthForbiddenException.class);

        verify(itemMapper, never()).insert(any(Item.class));
    }

    @Test
    void createStoresPendingItemAndJsonArrayImages() {
        User user = user(1L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        CreateItemRequest request = createRequest();
        request.setImages(List.of("https://img.example.com/a.jpg", "https://img.example.com/b.jpg"));
        when(categoryMapper.selectById(2L)).thenReturn(enabledCategory(2L));
        doAnswer(invocation -> {
            Item item = invocation.getArgument(0);
            item.setId(100L);
            return 1;
        }).when(itemMapper).insert(any(Item.class));

        ItemDTO result = itemService.create(user, request);

        ArgumentCaptor<Item> captor = ArgumentCaptor.forClass(Item.class);
        verify(itemMapper).insert(captor.capture());
        Item inserted = captor.getValue();
        assertThat(inserted.getSellerId()).isEqualTo(1L);
        assertThat(inserted.getStatus()).isEqualTo(ItemStatus.PENDING);
        assertThat(inserted.getAuditStatus()).isEqualTo("PENDING");
        assertThat(inserted.getImageUrls())
                .isEqualTo("[\"https://img.example.com/a.jpg\",\"https://img.example.com/b.jpg\"]");

        assertThat(result.getId()).isEqualTo(100L);
        assertThat(result.getStatus()).isEqualTo(ItemStatus.PENDING);
        assertThat(result.getCondition()).isEqualTo("九成新");
        assertThat(result.getImages()).containsExactly(
                "https://img.example.com/a.jpg",
                "https://img.example.com/b.jpg"
        );
    }

    @Test
    void updateRejectsNonOwner() {
        User owner = user(1L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        User other = user(2L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        when(itemMapper.selectById(100L)).thenReturn(item(100L, owner.getId(), ItemStatus.PENDING));
        UpdateItemRequest request = new UpdateItemRequest();
        request.setTitle("新标题");

        assertThatThrownBy(() -> itemService.update(other, 100L, request))
                .isInstanceOf(AuthForbiddenException.class);

        verify(itemMapper, never()).updateById(any(Item.class));
    }

    @Test
    void offShelfAndOnShelfEnforceStatusTransitions() {
        User owner = user(1L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        Item onSale = item(100L, owner.getId(), ItemStatus.ON_SALE);
        Item offShelf = item(100L, owner.getId(), ItemStatus.OFF_SHELF);
        when(itemMapper.selectById(100L)).thenReturn(onSale, offShelf);

        ItemDTO offResult = itemService.offShelf(owner, 100L);
        assertThat(offResult.getStatus()).isEqualTo(ItemStatus.OFF_SHELF);

        Item pending = item(100L, owner.getId(), ItemStatus.PENDING);
        when(itemMapper.selectById(100L)).thenReturn(offShelf, pending);
        ItemDTO onResult = itemService.onShelf(owner, 100L);
        assertThat(onResult.getStatus()).isEqualTo(ItemStatus.PENDING);
        assertThat(onResult.getAuditStatus()).isEqualTo("PENDING");
    }

    @Test
    void searchUsesFiltersCampusPriorityAndPriceSort() {
        User user = user(1L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        Item found = item(100L, 2L, ItemStatus.ON_SALE);
        when(itemMapper.searchOnSale(
                ArgumentMatchers.<Page<Item>>any(),
                eq("book!%"),
                eq(2L),
                eq(3L),
                eq(new BigDecimal("10.00")),
                eq(new BigDecimal("50.00")),
                eq("九成新"),
                eq(10L),
                eq("PRICE_ASC")
        )).thenAnswer(invocation -> {
            Page<Item> page = invocation.getArgument(0);
            page.setTotal(1);
            page.setRecords(List.of(found));
            return page;
        });

        ItemSearchRequest request = new ItemSearchRequest();
        request.setKeyword(" book% ");
        request.setCategoryId(2L);
        request.setCampusId(3L);
        request.setMinPrice(new BigDecimal("10.00"));
        request.setMaxPrice(new BigDecimal("50.00"));
        request.setCondition("九成新");
        request.setSort("price_asc");

        PageResult<ItemDTO> result = itemService.search(user, request);

        assertThat(result.getTotal()).isEqualTo(1);
        assertThat(result.getRecords()).extracting(ItemDTO::getId).containsExactly(100L);
        verify(itemMapper).searchOnSale(
                ArgumentMatchers.<Page<Item>>any(),
                eq("book!%"),
                eq(2L),
                eq(3L),
                eq(new BigDecimal("10.00")),
                eq(new BigDecimal("50.00")),
                eq("九成新"),
                eq(10L),
                eq("PRICE_ASC")
        );
    }

    @Test
    void searchRejectsInvalidPriceRange() {
        ItemSearchRequest request = new ItemSearchRequest();
        request.setMinPrice(new BigDecimal("20.00"));
        request.setMaxPrice(new BigDecimal("10.00"));

        assertThatThrownBy(() -> itemService.search(null, request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("最低价格");
    }

    @Test
    void detailReturnsSellerInfoForOnSaleItem() {
        User seller = user(2L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        seller.setNickname("卖家昵称");
        seller.setCreditScore(96);
        when(itemMapper.selectById(100L)).thenReturn(item(100L, 2L, ItemStatus.ON_SALE));
        when(userMapper.selectById(2L)).thenReturn(seller);

        ItemDetailDTO result = itemService.getDetail(null, 100L);

        assertThat(result.getSellerNickname()).isEqualTo("卖家昵称");
        assertThat(result.getSellerAuthStatus()).isEqualTo(AuthStatus.VERIFIED);
        assertThat(result.getSellerCreditScore()).isEqualTo(96);
    }

    @Test
    void detailHidesNonOnSaleItemFromOtherUsers() {
        User other = user(3L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        when(itemMapper.selectById(100L)).thenReturn(item(100L, 2L, ItemStatus.PENDING));

        assertThatThrownBy(() -> itemService.getDetail(other, 100L))
                .isInstanceOf(AuthForbiddenException.class);
    }

    @Test
    void detailAllowsOwnerAndAdminToViewNonOnSaleItem() {
        User owner = user(2L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        User admin = user(1L, 10L, UserRole.ADMIN, AuthStatus.VERIFIED);
        when(itemMapper.selectById(100L)).thenReturn(item(100L, 2L, ItemStatus.PENDING));
        when(userMapper.selectById(2L)).thenReturn(owner);

        assertThat(itemService.getDetail(owner, 100L).getId()).isEqualTo(100L);
        assertThat(itemService.getDetail(admin, 100L).getId()).isEqualTo(100L);
    }

    @Test
    void listMyItemsFiltersByStatusAndPaginates() {
        User user = user(1L, 10L, UserRole.USER, AuthStatus.VERIFIED);
        Item sale = item(100L, 1L, ItemStatus.ON_SALE);
        when(itemMapper.selectPage(
                ArgumentMatchers.<Page<Item>>any(),
                ArgumentMatchers.<Wrapper<Item>>any()
        )).thenAnswer(invocation -> {
            Page<Item> page = invocation.getArgument(0);
            page.setRecords(List.of(sale));
            page.setTotal(1);
            return page;
        });

        PageResult<ItemDTO> result = itemService.listMyItems(user, "on_sale", 1, 10);

        assertThat(result.getTotal()).isEqualTo(1);
        assertThat(result.getRecords()).extracting(ItemDTO::getStatus).containsExactly(ItemStatus.ON_SALE);
    }

    private CreateItemRequest createRequest() {
        CreateItemRequest request = new CreateItemRequest();
        request.setTitle("计算机教材");
        request.setDescription("九成新，无笔记");
        request.setPrice(new BigDecimal("35.00"));
        request.setOriginalPrice(new BigDecimal("89.00"));
        request.setCondition("九成新");
        request.setCategoryId(2L);
        request.setCampusId(10L);
        request.setDeliveryMethod("CAMPUS_MEET");
        request.setImages(List.of("https://img.example.com/a.jpg"));
        return request;
    }

    private User user(Long id, Long campusId, String role, String authStatus) {
        User user = new User();
        user.setId(id);
        user.setCampusId(campusId);
        user.setRole(role);
        user.setAuthStatus(authStatus);
        user.setStatus("ACTIVE");
        user.setNickname("用户" + id);
        user.setCreditScore(100);
        return user;
    }

    private Category enabledCategory(Long id) {
        Category category = new Category();
        category.setId(id);
        category.setStatus("ENABLED");
        return category;
    }

    private Item item(Long id, Long sellerId, ItemStatus status) {
        Item item = new Item();
        item.setId(id);
        item.setSellerId(sellerId);
        item.setCategoryId(2L);
        item.setCampusId(10L);
        item.setTitle("计算机教材");
        item.setDescription("九成新，无笔记");
        item.setItemCondition("九成新");
        item.setPrice(new BigDecimal("35.00"));
        item.setOriginalPrice(new BigDecimal("89.00"));
        item.setImageUrls("[\"https://img.example.com/a.jpg\"]");
        item.setDeliveryMethod("CAMPUS_MEET");
        item.setStatus(status);
        item.setAuditStatus("PENDING");
        item.setViewCount(0);
        item.setCreatedAt(LocalDateTime.of(2026, 12, 14, 12, 0));
        item.setUpdatedAt(LocalDateTime.of(2026, 12, 14, 12, 0));
        return item;
    }
}
