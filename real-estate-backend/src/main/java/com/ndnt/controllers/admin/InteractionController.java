package com.ndnt.controllers.admin;

import com.ndnt.model.dto.InteractionDTO;
import com.ndnt.model.dto.request.InteractionRequestDTO;
import com.ndnt.model.dto.response.ResponseDTO;
import com.ndnt.services.interfaces.property.PropertyService;
import com.ndnt.services.interfaces.customer.AssignmentInteractionService;
import com.ndnt.services.interfaces.customer.InteractionService;
import com.ndnt.services.interfaces.customer.InteractionTypeService;
import com.ndnt.services.interfaces.user.UserService;
import com.ndnt.utils.SecurityUtils;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;
import java.util.stream.Collectors;

@RestController

@RequestMapping("/admin")
public class InteractionController {
    @Autowired
    private InteractionService interactionService;
    @Autowired
    private UserService userService;
    @Autowired
    private InteractionTypeService interactionTypeService;
    @Autowired
    private PropertyService propertyService;
    @Autowired
    private AssignmentInteractionService assignmentInteractionService;

    private void requireAssignedInteraction(Integer id) {
        if (SecurityUtils.getAuthorities().contains("ROLE_ADMIN")) return;
        Integer staffId = userService.findByUsername(SecurityUtils.getUsername()).getId();
        if (id == null || !assignmentInteractionService.isStaffOfInteraction(staffId, id)) {
            throw new AccessDeniedException("Nhân viên chỉ được xử lý tương tác đã được phân công.");
        }
    }
    @GetMapping("/interactions-list")
    public ModelAndView listInteraction(@RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "8") int size,
                                        @ModelAttribute("search") InteractionRequestDTO searchDTO) {
        ModelAndView mav = new ModelAndView("interaction/list");
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by("id").descending());

        if (SecurityUtils.getAuthorities().contains("ROLE_STAFF")) {
            String username = SecurityUtils.getUsername();
            Integer staffId = this.userService.findByUsername(username).getId();
            searchDTO.setStaffId(staffId);
        }
        Page<InteractionDTO> interactionPage = this.interactionService.getInteractions(searchDTO, pageable);

        if (SecurityUtils.getAuthorities().contains("ROLE_ADMIN")) {
            mav.addObject("staffs", this.userService.getListStaff());
        }
        mav.addObject("interactions", interactionPage.getContent());
        mav.addObject("currentPage", page);
        mav.addObject("totalPages", interactionPage.getTotalPages());
        mav.addObject("totalItems", interactionPage.getTotalElements());
        mav.addObject("interactionTypes", this.interactionTypeService.getInteractionTypes());
        mav.addObject("search", searchDTO);

        int windowSize = 5;
        int startPage = Math.max(1, page - windowSize / 2);
        int endPage = Math.min(interactionPage.getTotalPages(), page + windowSize / 2);
        if (endPage - startPage + 1 < windowSize) {
            if (startPage == 1) {
                endPage = Math.min(interactionPage.getTotalPages(), startPage + windowSize - 1);
            } else if (endPage == interactionPage.getTotalPages()) {
                startPage = Math.max(1, endPage - windowSize + 1);
            }
        }
        mav.addObject("startPage", startPage);
        mav.addObject("endPage", endPage);
        return mav;
    }

    @GetMapping("/interactions-edit")
    public ModelAndView addInteraction(@ModelAttribute(name = "interaction") InteractionDTO interactionDTO) {
        ModelAndView mav = new ModelAndView("interaction/edit");
        mav.addObject("users", this.userService.getUsers());
        mav.addObject("interactionTypes", this.interactionTypeService.getInteractionTypes());
        mav.addObject("properties", this.propertyService.getProperties());
        return mav;
    }

    @GetMapping("/interactions-edit-{id}")
    public ModelAndView editInteraction(@PathVariable Integer id) {
        ModelAndView mav = new ModelAndView("interaction/edit");

        requireAssignedInteraction(id);

        InteractionDTO interactionDTO = this.interactionService.findById(id);
        if (interactionDTO == null) {
            mav.setViewName("error/error");
            return mav;
        }

        mav.addObject("interaction", interactionDTO);
        mav.addObject("users", this.userService.getUsers());
        mav.addObject("interactionTypes", this.interactionTypeService.getInteractionTypes());
        mav.addObject("properties", this.propertyService.getProperties());
        return mav;
    }

    @PostMapping("/api/interactions")
    public ResponseEntity<?> createOrUpdateInteraction(@Valid @RequestBody InteractionDTO interactionDTO, BindingResult bindingResult) {
        requireAssignedInteraction(interactionDTO.getId());
        if (bindingResult.hasErrors()) {
            List<String> errors = bindingResult.getFieldErrors()
                    .stream()
                    .map(FieldError::getDefaultMessage)
                    .collect(Collectors.toList());
            return ResponseEntity.badRequest().body(errors);
        }

        this.interactionService.createOrUpdateInteraction(interactionDTO);

        ResponseDTO responseDTO = new ResponseDTO();
        if (interactionDTO.getId() != null) {
            responseDTO.setMessage("Cập nhập lịch sử liên hệ thành công!");
        } else {
            responseDTO.setMessage("Thêm lịch sử liên hệ thành công!");

        }
        responseDTO.setData(interactionDTO);
        return ResponseEntity.ok(responseDTO);
    }

    @DeleteMapping("/api/interactions/{id}")
    public ResponseEntity<?> deleteInteraction(@PathVariable Integer id) {
        requireAssignedInteraction(id);
        this.interactionService.deleteInteraction(id);
        return ResponseEntity.noContent().build();
    }
}
