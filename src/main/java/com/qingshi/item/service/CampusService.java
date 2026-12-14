package com.qingshi.item.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qingshi.item.dto.CampusDTO;
import com.qingshi.item.entity.Campus;
import com.qingshi.item.mapper.CampusMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CampusService {

    private final CampusMapper campusMapper;

    public List<CampusDTO> listEnabled() {
        return campusMapper.selectList(new LambdaQueryWrapper<Campus>()
                        .eq(Campus::getStatus, "ENABLED")
                        .orderByAsc(Campus::getSortOrder)
                        .orderByAsc(Campus::getId))
                .stream()
                .map(this::toDto)
                .toList();
    }

    private CampusDTO toDto(Campus campus) {
        CampusDTO dto = new CampusDTO();
        dto.setId(campus.getId());
        dto.setName(campus.getName());
        dto.setStatus(campus.getStatus());
        dto.setSortOrder(campus.getSortOrder());
        dto.setCreatedAt(campus.getCreatedAt());
        return dto;
    }
}
