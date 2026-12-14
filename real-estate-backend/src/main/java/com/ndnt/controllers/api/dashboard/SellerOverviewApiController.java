package com.ndnt.controllers.api.dashboard;

import com.ndnt.model.dto.response.ResponseDTO;
import com.ndnt.services.interfaces.dashboard.SellerOverviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/secure/seller/overview")
@RequiredArgsConstructor
public class SellerOverviewApiController {
    private final SellerOverviewService overviewService;

    @GetMapping
    public ResponseDTO getOverview() {
        ResponseDTO response = new ResponseDTO();
        response.setMessage("Success");
        response.setData(overviewService.getOverview());
        return response;
    }
}
