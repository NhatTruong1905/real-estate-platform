package com.ndnt.services.impl.user;

import com.ndnt.services.interfaces.storage.ImageStorageService;
import com.ndnt.controlleradvices.exceptions.StorageProblem;
import com.ndnt.model.dto.ProfileUpdateDTO;
import com.ndnt.controlleradvices.exceptions.DuplicateEmailException;
import com.ndnt.controlleradvices.exceptions.DuplicatePhoneException;
import com.ndnt.controlleradvices.exceptions.DuplicateUsernameException;
import com.ndnt.converter.UserConverter;
import com.ndnt.model.dto.UserAdminDTO;
import com.ndnt.model.dto.UserDTO;
import com.ndnt.model.dto.UserInfoDTO;
import com.ndnt.model.dto.request.UserRequestDTO;
import com.ndnt.model.entity.UserEntity;
import com.ndnt.repositories.RoleRepository;
import com.ndnt.repositories.UserRepository;
import com.ndnt.services.interfaces.user.UserService;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@Transactional
public class UserServiceImpl implements UserService {
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserConverter userConverter;

    @Autowired
    private BCryptPasswordEncoder bCryptPasswordEncoder;

    @Autowired
    private ImageStorageService imageStorage;

    @Autowired
    private RoleRepository roleRepository;


    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UserEntity userEntity = this.userRepository.getUserByUsername(username);
        if (userEntity == null) {
            throw new UsernameNotFoundException("Không tồn tại!");
        }

        Set<GrantedAuthority> authorities = new HashSet<>();
        authorities.add(new SimpleGrantedAuthority(userEntity.getRole().getCode()));

        return new org.springframework.security.core.userdetails.User(userEntity.getUsername(),
                userEntity.getPassword(), authorities);
    }

    @Override
    public Page<UserDTO> getUsers(UserRequestDTO searchDTO, Pageable pageable) {
        Specification<UserEntity> spec = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();

            predicates.add(builder.equal(root.get("status"), 1));

            if (searchDTO != null) {
                if (searchDTO.getUsername() != null && !searchDTO.getUsername().isBlank())
                    predicates.add(builder.like(root.get("username"), "%" + searchDTO.getUsername().trim() + "%"));
                if (searchDTO.getFullname() != null && !searchDTO.getFullname().isBlank())
                    predicates.add(builder.like(root.get("fullname"), "%" + searchDTO.getFullname().trim() + "%"));
                if (searchDTO.getEmail() != null && !searchDTO.getEmail().isBlank())
                    predicates.add(builder.like(root.get("email"), "%" + searchDTO.getEmail().trim() + "%"));
                if (searchDTO.getPhone() != null && !searchDTO.getPhone().isBlank())
                    predicates.add(builder.like(root.get("phone"), "%" + searchDTO.getPhone().trim() + "%"));
                if (searchDTO.getStaffId() != null) {
                    predicates.add(builder.equal(root.join("assignmentUserUsers").join("staff").get("id"), searchDTO.getStaffId()));
                }
                if (searchDTO.getRoleId() != null) {
                    predicates.add(builder.equal(root.join("role").get("id"), searchDTO.getRoleId()));
                }
            }
            return builder.and(predicates.toArray(new Predicate[0]));
        };

        return this.userRepository.findAll(spec, pageable).map(u -> {
            UserDTO uDTO = this.userConverter.toUserDTO(u);
            if (u.getRole() != null) {
                uDTO.setRoleCode(u.getRole().getCode());
                uDTO.setRoleName(u.getRole().getName());
                uDTO.setRoleId(u.getRole().getId());
            }
            return uDTO;
        });
    }

    @Override
    public List<UserDTO> getUsers() {
        List<UserEntity> userEntities = this.userRepository.findAllByStatusAndRole_Code(1, "ROLE_USER");
        List<UserDTO> userDTOs = new ArrayList<>();
        for (UserEntity uEntity : userEntities) {
            UserDTO uDTO = this.userConverter.toUserDTO(uEntity);
            if (uEntity.getRole() != null) {
                uDTO.setRoleId(uEntity.getRole().getId());
                uDTO.setRoleCode(uEntity.getRole().getCode());
                uDTO.setRoleName(uEntity.getRole().getName());
            }
            userDTOs.add(uDTO);
        }
        return userDTOs;
    }

    @Override
    public List<UserDTO> getListStaff() {
        List<UserEntity> userEntities = this.userRepository.findAllByStatusAndRole_Code(1, "ROLE_STAFF");
        List<UserDTO> userDTOs = new ArrayList<>();
        for (UserEntity uEntity : userEntities) {
            UserDTO uDTO = this.userConverter.toUserDTO(uEntity);
            if (uEntity.getRole() != null) {
                uDTO.setRoleId(uEntity.getRole().getId());
                uDTO.setRoleCode(uEntity.getRole().getCode());
                uDTO.setRoleName(uEntity.getRole().getName());
            }
            userDTOs.add(uDTO);
        }
        return userDTOs;
    }

    @Override
    public UserDTO findById(Integer id) {
        return this.userConverter.toUserDTO(this.userRepository.findById(id).get());
    }

    @Override
    public void deleteUser(Integer id) {
        UserEntity userEntity = this.userRepository.findById(id).get();
        userEntity.setStatus(0);
        this.userRepository.save(userEntity);
    }

    @Override
    public void createOrUpdateUser(UserAdminDTO userDTO) {
        UserEntity userEntity = this.userConverter.toUserEntity(userDTO);
        if (userDTO.getId() == null) {
            if (userDTO.getUsername() != null
                    && !userDTO.getUsername().isEmpty()
                    && this.userRepository.existsByUsername(userDTO.getUsername().trim())) {
                throw new DuplicateUsernameException("Tên đăng nhập đã tồn tại! Thử tên khác!");
            }
            if (userDTO.getPhone() != null
                    && !userDTO.getPhone().isEmpty()
                    && this.userRepository.existsByPhone(userDTO.getPhone().trim())) {
                throw new DuplicatePhoneException("Số điện thoại người dùng đã tồn tại! Thử số khác!");
            }
            if (userDTO.getEmail() != null
                    && !userDTO.getEmail().isEmpty()
                    && this.userRepository.existsByEmail(userDTO.getEmail().trim())) {
                throw new DuplicateEmailException("Email người dùng đã tồn tại! Thử số khác!");
            }
            userEntity.setPassword(this.bCryptPasswordEncoder.encode("123456"));
        } else {
            if (userDTO.getPassword() != null && !userDTO.getPassword().trim().isEmpty()) {
                userEntity.setPassword(bCryptPasswordEncoder.encode(userDTO.getPassword()));
            } else {
                UserEntity oldUser = userRepository.findById(userDTO.getId()).get();
                userEntity.setPassword(oldUser.getPassword());
            }
        }

        if (hasImage(userDTO.getFile())) {
            String oldAvatar = userDTO.getId() == null ? null : userRepository.findById(userDTO.getId()).orElseThrow().getAvatar();
            userEntity.setAvatar(imageStorage.uploadAvatar(userDTO.getFile()));
            if (oldAvatar != null) imageStorage.retire(oldAvatar);
        } else {
            if (userDTO.getId() != null) {
                UserEntity oldUser = this.userRepository.findById(userDTO.getId()).get();
                userEntity.setAvatar(oldUser.getAvatar());
            }
        }
        this.userRepository.save(userEntity);
    }

    @Override
    public UserDTO findByUsername(String username) {
        UserEntity userEntity = this.userRepository.findByUsernameAndStatus(username, 1);
        if (userEntity == null) {
            return null;
        }

        return this.userConverter.toUserDTO(userEntity);
    }

    @Override
    public boolean authenticate(String username, String password) {
        UserEntity u = this.userRepository.findByUsername(username);
        return this.bCryptPasswordEncoder.matches(password, u.getPassword());
    }


    @Override
    public void createOrUpdateUser(UserInfoDTO userDTO) {
        if (userDTO.getId() == null) {
            UserEntity newUser = this.userConverter.toUserEntity(userDTO);

            if (userDTO.getUsername() != null && this.userRepository.existsByUsername(userDTO.getUsername().trim())) {
                throw new DuplicateUsernameException("Tên đăng nhập đã tồn tại! Thử tên khác!");
            }
            if (userDTO.getPhone() != null && this.userRepository.existsByPhone(userDTO.getPhone().trim())) {
                throw new DuplicatePhoneException("Số điện thoại này đã tồn tại! Thử số khác!");
            }
            if (userDTO.getEmail() != null && this.userRepository.existsByEmail(userDTO.getEmail().trim())) {
                throw new DuplicateEmailException("Email này đã tồn tại! Thử email khác!");
            }

            newUser.setPassword(bCryptPasswordEncoder.encode(userDTO.getPassword()));
            newUser.setRole(this.roleRepository.getByCode("ROLE_USER"));

            if (hasImage(userDTO.getFile())) {
                newUser.setAvatar(imageStorage.uploadAvatar(userDTO.getFile()));
            }
            this.userRepository.save(newUser);
        } else {
            UserEntity existingUser = this.userRepository.findById(userDTO.getId())
                    .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng để cập nhật!"));

            if (userDTO.getFullname() != null) {
                existingUser.setFullname(userDTO.getFullname());
            }
            if (userDTO.getPhone() != null && !userDTO.getPhone().trim().equals(existingUser.getPhone())) {
                if (this.userRepository.existsByPhone(userDTO.getPhone().trim())) {
                    throw new DuplicatePhoneException("Số điện thoại này đã được người khác sử dụng!");
                }
                existingUser.setPhone(userDTO.getPhone().trim());
            }
            if (userDTO.getEmail() != null && !userDTO.getEmail().trim().equals(existingUser.getEmail())) {
                if (this.userRepository.existsByEmail(userDTO.getEmail().trim())) {
                    throw new DuplicateEmailException("Email này đã được người khác sử dụng!");
                }
                existingUser.setEmail(userDTO.getEmail().trim());
            }
            if (userDTO.getPassword() != null && !userDTO.getPassword().trim().isEmpty()) {
                existingUser.setPassword(bCryptPasswordEncoder.encode(userDTO.getPassword()));
            }

            if (hasImage(userDTO.getFile())) {
                String oldAvatar = existingUser.getAvatar();
                existingUser.setAvatar(imageStorage.uploadAvatar(userDTO.getFile()));
                if (oldAvatar != null) imageStorage.retire(oldAvatar);
            }
            this.userRepository.save(existingUser);
        }
    }

    @Override
    public void updateProfile(String authenticatedUsername, ProfileUpdateDTO profile) {
        UserEntity user = userRepository.findActiveLocked(authenticatedUsername)
                .orElseThrow(() -> new StorageProblem(403, "FORBIDDEN", "Tài khoản không hợp lệ"));
        String phone = profile.getPhone();
        if (phone != null && !Objects.equals(phone.trim(), user.getPhone())) {
            phone = phone.trim();
            if (!phone.matches("0[0-9]{9}")) throw new StorageProblem(400, "INVALID_PHONE", "Số điện thoại phải bắt đầu bằng 0 và đủ 10 số");
            if (userRepository.existsByPhone(phone)) throw new DuplicatePhoneException("Số điện thoại đã được sử dụng");
            user.setPhone(phone);
        }
        if (profile.getFullname() != null) user.setFullname(profile.getFullname());
        if (profile.getEmail() != null && !Objects.equals(profile.getEmail().trim(), user.getEmail())) {
            String email = profile.getEmail().trim();
            if (userRepository.existsByEmail(email)) throw new DuplicateEmailException("Email đã được sử dụng");
            user.setEmail(email);
        }
        var file = profile.getFile();
        if (file != null && (!file.isEmpty() || (file.getOriginalFilename() != null && !file.getOriginalFilename().isBlank()))) {
            String oldAvatar = user.getAvatar();
            user.setAvatar(imageStorage.uploadAvatar(file));
            if (oldAvatar != null) imageStorage.retire(oldAvatar);
        }
        userRepository.saveAndFlush(user);
    }

    private boolean hasImage(org.springframework.web.multipart.MultipartFile file) {
        return file != null && (!file.isEmpty() || (file.getOriginalFilename() != null && !file.getOriginalFilename().isBlank()));
    }

    @Override
    public UserEntity findEntityByIdentifier(String identifier) {
        if (identifier == null || identifier.trim().isEmpty()) {
            return null;
        }
        return this.userRepository.findByIdentifier(identifier.trim());
    }

    @Override
    public void resetPassword(String identifier, String newPassword, String newEmail) {
        UserEntity user = findEntityByIdentifier(identifier);
        if (user == null) {
            throw new RuntimeException("Không tìm thấy tài khoản để đặt lại mật khẩu!");
        }

        user.setPassword(this.bCryptPasswordEncoder.encode(newPassword));

        if (newEmail != null && !newEmail.trim().isEmpty()) {
            String trimmedEmail = newEmail.trim();
            if (user.getEmail() == null || user.getEmail().trim().isEmpty() || !user.getEmail().equalsIgnoreCase(trimmedEmail)) {
                if (this.userRepository.existsByEmail(trimmedEmail) && (user.getEmail() == null || !user.getEmail().equalsIgnoreCase(trimmedEmail))) {
                    throw new DuplicateEmailException("Email này đã được tài khoản khác sử dụng!");
                }
                user.setEmail(trimmedEmail);
            }
        }

        this.userRepository.save(user);
    }
}

