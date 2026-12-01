package com.aiworkassistant.user.mapper;

import com.aiworkassistant.user.api.UserResponse;
import com.aiworkassistant.user.domain.User;
import com.aiworkassistant.user.domain.UserSettings;
import com.aiworkassistant.user.dto.UserSettingsResponse;
import java.util.ArrayList;
import java.util.List;
import org.mapstruct.Mapper;

@Mapper
public interface UserMapper {

    UserResponse toResponse(User user);

    UserSettingsResponse toResponse(UserSettings settings);

    default List<Integer> toDayList(short[] days) {
        List<Integer> result = new ArrayList<>(days.length);
        for (short day : days) {
            result.add((int) day);
        }
        return result;
    }
}
