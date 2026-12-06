package com.ndnt.services.user;

import com.ndnt.model.dto.RoleDTO;

import java.util.List;

public interface RoleService {
    List<RoleDTO> getRoles();

    RoleDTO findById(Integer id);

    void createOrUpdateRole(RoleDTO roleDTO);

    void deleteRole(Integer id);
}
