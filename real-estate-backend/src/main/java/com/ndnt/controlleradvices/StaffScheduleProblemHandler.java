package com.ndnt.controlleradvices;

import com.ndnt.controllers.admin.StaffScheduleController;
import com.ndnt.controlleradvices.exceptions.PropertyProblem;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

@ControllerAdvice(assignableTypes=StaffScheduleController.class) @Order(-10)
public class StaffScheduleProblemHandler {
    @ExceptionHandler({org.springframework.web.bind.MissingServletRequestParameterException.class,
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class})
    public ModelAndView invalid(Exception error) {
        return problem(new PropertyProblem(422,"VALIDATION_ERROR","Kiểm tra ngày, giờ và chọn ít nhất một thứ, một ca trước khi tiếp tục."));
    }
    @ExceptionHandler(PropertyProblem.class)
    public ModelAndView problem(PropertyProblem error) {
        var view=new ModelAndView("staff/error"); view.setStatus(org.springframework.http.HttpStatus.valueOf(error.getStatus()));
        view.addObject("errorMessage",error.getMessage()); return view;
    }
    @ExceptionHandler({org.springframework.dao.OptimisticLockingFailureException.class,
            org.springframework.dao.PessimisticLockingFailureException.class,
            org.springframework.dao.DataIntegrityViolationException.class})
    public ModelAndView conflict(RuntimeException error) {
        return problem(new PropertyProblem(409,"SCHEDULE_CONFLICT","Dữ liệu lịch/nhân viên đã thay đổi. Vui lòng tải lại trước khi lưu."));
    }
}
