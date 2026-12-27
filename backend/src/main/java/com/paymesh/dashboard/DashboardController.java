package com.paymesh.dashboard;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
@Tag(name = "Dashboard", description = "Live financial KPIs, trends, and distribution analytics")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    public DashboardService.SummaryDto summary(@RequestParam(defaultValue = "30") int days) {
        return dashboardService.getSummary(days);
    }

    @GetMapping("/payment-trends")
    public List<DashboardService.TrendPointDto> trends(@RequestParam(defaultValue = "14") int days) {
        return dashboardService.getTrends(days);
    }

    @GetMapping("/payment-distribution")
    public DashboardService.DistributionDto distribution() {
        return dashboardService.getDistribution();
    }
}
