package com.qingshi.item.controller;

import com.qingshi.auth.service.AuthService;
import com.qingshi.common.PageResult;
import com.qingshi.common.Result;
import com.qingshi.item.dto.CreateItemRequest;
import com.qingshi.item.dto.ItemDTO;
import com.qingshi.item.dto.ItemDetailDTO;
import com.qingshi.item.dto.ItemSearchRequest;
import com.qingshi.item.dto.UpdateItemRequest;
import com.qingshi.item.service.ItemService;
import com.qingshi.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/item")
@RequiredArgsConstructor
public class ItemController {

    private final AuthService authService;
    private final ItemService itemService;

    @PostMapping
    public Result<ItemDTO> create(
            HttpServletRequest request,
            @Valid @RequestBody CreateItemRequest createRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(itemService.create(currentUser, createRequest));
    }

    @PutMapping("/{id}")
    public Result<ItemDTO> update(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody UpdateItemRequest updateRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(itemService.update(currentUser, id, updateRequest));
    }

    @PutMapping("/{id}/off-shelf")
    public Result<ItemDTO> offShelf(HttpServletRequest request, @PathVariable Long id) {
        User currentUser = authService.currentUser(request);
        return Result.success(itemService.offShelf(currentUser, id));
    }

    @PutMapping("/{id}/on-shelf")
    public Result<ItemDTO> onShelf(HttpServletRequest request, @PathVariable Long id) {
        User currentUser = authService.currentUser(request);
        return Result.success(itemService.onShelf(currentUser, id));
    }

    @GetMapping("/my")
    public Result<PageResult<ItemDTO>> myItems(
            HttpServletRequest request,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        User currentUser = authService.currentUser(request);
        return Result.success(itemService.listMyItems(currentUser, status, page, size));
    }

    @GetMapping("/search")
    public Result<PageResult<ItemDTO>> search(
            HttpServletRequest request,
            @Valid @ModelAttribute ItemSearchRequest searchRequest) {
        User currentUser = authService.optionalCurrentUser(request);
        return Result.success(itemService.search(currentUser, searchRequest));
    }

    @GetMapping("/{id}")
    public Result<ItemDetailDTO> getDetail(HttpServletRequest request, @PathVariable Long id) {
        User currentUser = authService.optionalCurrentUser(request);
        return Result.success(itemService.getDetail(currentUser, id));
    }
}
