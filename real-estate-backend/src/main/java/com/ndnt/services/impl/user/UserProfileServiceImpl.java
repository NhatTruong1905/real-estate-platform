package com.ndnt.services.impl.user;

import com.ndnt.model.dto.ProfileUpdateDTO;
import com.ndnt.model.dto.UserDTO;
import com.ndnt.services.interfaces.user.UserProfileService;
import com.ndnt.services.interfaces.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserProfileServiceImpl implements UserProfileService {
    private final UserService userService;

    @Override
    public UserDTO getProfileByUsername(String username) {
        return userService.findByUsername(username);
    }

    @Override
    public void updateProfile(String username, ProfileUpdateDTO infoDTO) {
        userService.updateProfile(username, infoDTO);
    }
}
