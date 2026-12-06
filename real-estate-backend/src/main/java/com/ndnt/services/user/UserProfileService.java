package com.ndnt.services.user;

import com.ndnt.model.dto.ProfileUpdateDTO;
import com.ndnt.model.dto.UserDTO;

public interface UserProfileService {
    UserDTO getProfileByUsername(String username);

    void updateProfile(String username, ProfileUpdateDTO infoDTO);
}
