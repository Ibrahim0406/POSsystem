package pl.com.possystem.mapper;

import pl.com.possystem.entity.User;
import pl.com.possystem.payload.dto.UserProfileDTO;

public class UserProfileMapper {

    public static UserProfileDTO toDTO(User user) {
        UserProfileDTO profile = new UserProfileDTO();
        profile.setId(user.getId());
        profile.setFullName(user.getFullName());
        profile.setEmail(user.getEmail());
        profile.setPhone(user.getPhone());
        return profile;
    }
}
