package com.qingshi.user.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ReminderPreferenceRequest {

    @NotNull(message = "提醒开关不能为空")
    private Boolean enabled;
}
