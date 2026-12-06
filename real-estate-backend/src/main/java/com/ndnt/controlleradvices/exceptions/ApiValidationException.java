package com.ndnt.controlleradvices.exceptions;

import com.ndnt.model.dto.response.ResponseDTO;
import lombok.Getter;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

@Getter
public class ApiValidationException extends RuntimeException {
    private final Object errorBody;

    public ApiValidationException(Object errorBody, String message) {
        super(message);
        this.errorBody = errorBody;
    }

    public static void checkFieldMap(BindingResult bindingResult) {
        if (!bindingResult.hasErrors()) {
            return;
        }
        Map<String, String> errors = new HashMap<>();
        for (FieldError fieldError : bindingResult.getFieldErrors()) {
            errors.put(fieldError.getField(), fieldError.getDefaultMessage());
        }
        throw new ApiValidationException(errors, "Dữ liệu đầu vào không hợp lệ.");
    }

    public static void checkPropertyForm(BindingResult bindingResult) {
        if (!bindingResult.hasErrors()) {
            return;
        }
        Map<String, String> errors = bindingResult.getFieldErrors().stream()
                .collect(Collectors.toMap(FieldError::getField, ApiValidationException::propertyValidationMessage,
                        (first, next) -> first, LinkedHashMap::new));
        ResponseDTO response = new ResponseDTO();
        response.setMessage("Vui lòng kiểm tra các trường được đánh dấu.");
        response.setDetail("VALIDATION_ERROR");
        response.setData(errors);
        throw new ApiValidationException(response, response.getMessage());
    }

    public static void checkPageBounds(Integer page, Integer limit) {
        if ((page != null && page < 1) || (limit != null && (limit < 1 || limit > 100))) {
            throw new ApiValidationException(
                    Map.of("message", "page phải từ 1; limit phải từ 1 đến 100."),
                    "page phải từ 1; limit phải từ 1 đến 100."
            );
        }
    }

    private static String propertyValidationMessage(FieldError error) {
        if (!error.isBindingFailure()) return error.getDefaultMessage();
        return switch (error.getField()) {
            case "price" -> "Giá bất động sản phải là số hợp lệ.";
            case "area" -> "Diện tích phải là số hợp lệ.";
            case "floorCount" -> "Số tầng phải là số nguyên hợp lệ.";
            case "bedroomCount" -> "Số phòng ngủ phải là số nguyên hợp lệ.";
            case "bathroomCount" -> "Số phòng tắm phải là số nguyên hợp lệ.";
            case "typeId" -> "Lựa chọn loại hình giao dịch không hợp lệ. Vui lòng chọn lại.";
            case "categoryId" -> "Lựa chọn phân khúc bất động sản không hợp lệ. Vui lòng chọn lại.";
            case "wardId" -> "Lựa chọn phường/xã không hợp lệ. Vui lòng chọn lại.";
            default -> "Giá trị không hợp lệ. Vui lòng kiểm tra lại.";
        };
    }
}
